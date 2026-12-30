package com.roomit.roomit.branch.service;

import com.roomit.roomit.branch.domain.BranchImage;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.repository.BranchImageRepository;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.storage.ImageFormat;
import com.roomit.roomit.global.storage.ImageStorageService;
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

@Service
@RequiredArgsConstructor
public class BranchImageService {

    // 지점 하나에 올릴 수 있는 사진 수 (이미 올린 사진 포함)
    private static final int MAX_IMAGES = 5;

    private final BranchDataAccess branches;
    private final BranchImageRepository images;
    private final ImageStorageService storage;

    @Transactional
    public List<String> addImages(Long branchId, BranchActor actor, List<MultipartFile> files) {
        if (files.isEmpty()) {
            throw new BusinessException(BranchErrorCode.INVALID_BRANCH_IMAGE);
        }
        List<ImageFormat> formats = files.stream()
                .map(file -> ImageFormat.detect(file)
                        // jpg, png, webp만 허용 (공통 코드는 GIF도 인식하므로 여기서 거름)
                        .filter(format -> format != ImageFormat.GIF)
                        .orElseThrow(() -> new BusinessException(BranchErrorCode.INVALID_BRANCH_IMAGE)))
                .toList();

        // 같은 지점에 사진을 동시에 추가해도 정렬 순서가 겹치지 않도록 한다.
        var branch = branches.lockActiveBranch(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));
        // branchId만으로 업로드를 허용하지 않고, 토큰 회원이 ADMIN이거나 실제 담당자인지 확인한다.
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        List<BranchImage> existing = images.findByBranchIdOrderBySortOrderAscIdAsc(branchId);
        // 위에서 지점을 잠갔기 때문에 동시에 올려도 최대 장수를 넘지 않는다.
        if (existing.size() + files.size() > MAX_IMAGES) {
            throw new BusinessException(BranchErrorCode.BRANCH_IMAGE_LIMIT_EXCEEDED);
        }
        int sortOrder = existing.isEmpty() ? 0 : existing.getLast().getSortOrder() + 1;

        List<String> attemptedKeys = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    attemptedKeys.forEach(storage::deleteAfterRollback);
                }
            }
        });

        List<BranchImage> added = new ArrayList<>();
        for (int index = 0; index < files.size(); index++) {
            ImageFormat format = formats.get(index);
            String key = BranchImage.storageDirectory(branchId) + "/" + UUID.randomUUID() + "." + format.extension();
            attemptedKeys.add(key);
            storage.upload(files.get(index), key, format.contentType());
            added.add(new BranchImage(branchId, key, sortOrder++));
        }
        return images.saveAll(added).stream().map(BranchImage::url).toList();
    }

    // 지점 사진 한 장을 삭제한다. ADMIN은 모든 지점, BRANCH_ADMIN은 담당 지점만 가능하다.
    @Transactional
    public void deleteImage(Long branchId, Long imageId, BranchActor actor) {
        // 같은 지점의 사진 추가·삭제가 동시에 처리되지 않도록 지점을 잠근다.
        var branch = branches.lockActiveBranch(branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_NOT_FOUND));
        if (!actor.canManage(branch)) {
            throw new BusinessException(BranchErrorCode.BRANCH_ADMIN_REQUIRED);
        }
        // 다른 지점의 사진 ID를 넣어 삭제하지 못하도록 지점 ID도 함께 확인한다.
        BranchImage image = images.findByIdAndBranchId(imageId, branchId)
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_IMAGE_NOT_FOUND));
        images.delete(image);

        // 외부 URL로 등록된 사진은 저장소에 파일이 없으므로 DB에서만 삭제한다.
        if (image.isStoredObject()) {
            String key = image.getLocation();
            // DB 삭제가 확정된 뒤에 파일을 지운다. 먼저 지우면 롤백됐을 때 파일 없는 사진이 남는다.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    // 저장소 삭제가 실패하면 로그만 남기는 기존 메서드를 재사용한다.
                    storage.deleteAfterRollback(key);
                }
            });
        }
    }

    public ResponseInputStream<GetObjectResponse> download(Long branchId, Long imageId) {
        BranchImage image = images.findByIdAndBranchId(imageId, branchId)
                .filter(BranchImage::isStoredObject)
                .filter(ignored -> branches.existsByIdAndDeletedAtIsNull(branchId))
                .orElseThrow(() -> new BusinessException(BranchErrorCode.BRANCH_IMAGE_NOT_FOUND));
        try {
            return storage.download(image.getLocation());
        } catch (NoSuchKeyException e) {
            throw new BusinessException(BranchErrorCode.BRANCH_IMAGE_NOT_FOUND);
        }
    }
}
