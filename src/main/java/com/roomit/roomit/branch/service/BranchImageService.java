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
