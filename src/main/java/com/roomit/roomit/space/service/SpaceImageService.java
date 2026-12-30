package com.roomit.roomit.space.service;

import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.storage.ImageFormat;
import com.roomit.roomit.global.storage.ImageStorageService;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceImage;
import com.roomit.roomit.space.exception.SpaceErrorCode;
import com.roomit.roomit.space.repository.SpaceImageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// 공간(방)별 사진 등록, 조회, 삭제. 지점 사진(BranchImageService)과 같은 방식으로 처리한다.
@Service
@RequiredArgsConstructor
public class SpaceImageService {

    // 공간 하나에 올릴 수 있는 사진 수 (이미 올린 사진 포함)
    private static final int MAX_IMAGES = 5;

    private final SpaceImageRepository images;
    private final ImageStorageService storage;

    @Transactional
    public List<String> addImages(Long branchId, Long spaceId, BranchActor actor, List<MultipartFile> files) {
        if (files.isEmpty()) {
            throw new BusinessException(SpaceErrorCode.INVALID_SPACE_IMAGE);
        }
        // 확장자가 아니라 파일 내용으로 이미지인지 확인한다.
        List<ImageFormat> formats = files.stream()
                .map(file -> ImageFormat.detect(file)
                        // jpg, png, webp만 허용 (공통 코드는 GIF도 인식하므로 여기서 거름)
                        .filter(format -> format != ImageFormat.GIF)
                        .orElseThrow(() -> new BusinessException(SpaceErrorCode.INVALID_SPACE_IMAGE)))
                .toList();

        lockManageableSpace(branchId, spaceId, actor);
        // 새 사진은 기존 사진 뒤에 붙인다.
        List<SpaceImage> existing = images.findBySpaceIdOrderBySortOrderAscIdAsc(spaceId);
        // 위에서 공간을 잠갔기 때문에 동시에 올려도 최대 장수를 넘지 않는다.
        if (existing.size() + files.size() > MAX_IMAGES) {
            throw new BusinessException(SpaceErrorCode.SPACE_IMAGE_LIMIT_EXCEEDED);
        }
        int sortOrder = existing.isEmpty() ? 0 : existing.getLast().getSortOrder() + 1;

        // DB 저장이 실패하면 이미 올린 파일을 저장소에서 지운다.
        List<String> attemptedKeys = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    attemptedKeys.forEach(storage::deleteAfterRollback);
                }
            }
        });

        List<SpaceImage> added = new ArrayList<>();
        for (int index = 0; index < files.size(); index++) {
            ImageFormat format = formats.get(index);
            String key = "spaces/" + spaceId + "/" + UUID.randomUUID() + "." + format.extension();
            attemptedKeys.add(key);
            storage.upload(files.get(index), key, format.contentType());
            added.add(new SpaceImage(spaceId, key, sortOrder++));
        }
        return images.saveAll(added).stream().map(SpaceImage::url).toList();
    }

    @Transactional
    public void deleteImage(Long branchId, Long spaceId, Long imageId, BranchActor actor) {
        lockManageableSpace(branchId, spaceId, actor);
        // 다른 공간의 사진 ID를 넣어 삭제하지 못하도록 공간 ID도 함께 확인한다.
        SpaceImage image = images.findByIdAndSpaceId(imageId, spaceId)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.SPACE_IMAGE_NOT_FOUND));
        images.delete(image);

        // DB 삭제가 확정된 뒤에 파일을 지운다. 먼저 지우면 롤백됐을 때 파일 없는 사진이 남는다.
        String key = image.getLocation();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 저장소 삭제가 실패하면 로그만 남기는 기존 메서드를 재사용한다.
                storage.deleteAfterRollback(key);
            }
        });
    }

    public ResponseInputStream<GetObjectResponse> download(Long spaceId, Long imageId) {
        SpaceImage image = images.findByIdAndSpaceId(imageId, spaceId)
                .filter(ignored -> images.existsActiveSpace(spaceId))
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.SPACE_IMAGE_NOT_FOUND));
        try {
            return storage.download(image.getLocation());
        } catch (NoSuchKeyException e) {
            throw new BusinessException(SpaceErrorCode.SPACE_IMAGE_NOT_FOUND);
        }
    }

    // ADMIN은 모든 지점, BRANCH_ADMIN은 담당 지점의 공간만 관리할 수 있다.
    private void lockManageableSpace(Long branchId, Long spaceId, BranchActor actor) {
        Space space = images.lockActiveSpaceInBranch(spaceId, branchId)
                .orElseThrow(() -> new BusinessException(SpaceErrorCode.SPACE_NOT_FOUND));
        if (!actor.canManage(space.getBranch())) {
            throw new BusinessException(SpaceErrorCode.BRANCH_ADMIN_ACCESS_DENIED);
        }
    }
}
