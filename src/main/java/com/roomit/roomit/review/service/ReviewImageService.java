package com.roomit.roomit.review.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.storage.ImageFormat;
import com.roomit.roomit.global.storage.ImageStorageService;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.domain.ReviewImage;
import com.roomit.roomit.review.exception.ReviewErrorCode;
import com.roomit.roomit.review.repository.ReviewImageRepository;
import com.roomit.roomit.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewImageService {

    // 리뷰 하나에 올릴 수 있는 사진 수
    private static final int MAX_IMAGES = 5;

    // 리뷰 작성 후 사진을 바꿀 수 있는 기간 (리뷰 수정과 같음)
    private static final int EDIT_PERIOD_DAYS = 5;

    private final ReviewRepository reviewRepository;
    private final ReviewImageRepository reviewImageRepository;
    private final ImageStorageService storage;

    // ===== 올리기 =====

    @Transactional
    public List<ReviewImage> addImages(Long reviewId, Long memberId, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new BusinessException(ReviewErrorCode.INVALID_REVIEW_IMAGE);
        }
        // 하나라도 잘못된 파일이면 아무것도 올리지 않음
        List<ImageFormat> formats = files.stream().map(this::detectFormat).toList();

        // 리뷰를 잠그고 확인 (동시에 올려도 5장을 넘지 않게)
        Review review = findMyReviewForUpdate(reviewId, memberId);

        List<ReviewImage> existing = reviewImageRepository.findByReviewIdOrderBySortOrderAscIdAsc(reviewId);
        if (existing.size() + files.size() > MAX_IMAGES) {
            throw new BusinessException(ReviewErrorCode.REVIEW_IMAGE_LIMIT_EXCEEDED);
        }
        int sortOrder = existing.isEmpty() ? 0 : existing.getLast().getSortOrder() + 1;

        // 저장에 실패하면 이미 올린 파일을 저장소에서 지움
        List<String> uploadedKeys = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    uploadedKeys.forEach(storage::deleteAfterRollback);
                }
            }
        });

        List<ReviewImage> added = new ArrayList<>();
        for (int index = 0; index < files.size(); index++) {
            ImageFormat format = formats.get(index);
            String key = ReviewImage.storageDirectory(review.getId())
                    + "/" + UUID.randomUUID() + "." + format.extension();
            uploadedKeys.add(key);
            storage.upload(files.get(index), key, format.contentType());
            added.add(new ReviewImage(reviewId, key, sortOrder++));
        }
        return reviewImageRepository.saveAll(added);
    }

    // ===== 조회 =====

    // 사진 파일 내려주기 (삭제된 리뷰의 사진은 안 보임)
    public ResponseInputStream<GetObjectResponse> download(Long reviewId, Long imageId) {
        ReviewImage image = reviewImageRepository.findByIdAndReviewId(imageId, reviewId)
                .filter(ignored -> reviewRepository.findByIdAndDeletedAtIsNull(reviewId).isPresent())
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_IMAGE_NOT_FOUND));
        try {
            return storage.download(image.getLocation());
        } catch (NoSuchKeyException e) {
            throw new BusinessException(ReviewErrorCode.REVIEW_IMAGE_NOT_FOUND);
        }
    }

    // 리뷰 번호별 사진 주소 (목록 응답용, 한 번에 조회)
    public Map<Long, List<String>> findUrls(Collection<Long> reviewIds) {
        if (reviewIds.isEmpty()) {
            return Map.of();
        }
        return reviewImageRepository.findByReviewIdInOrderBySortOrderAscIdAsc(reviewIds).stream()
                .collect(Collectors.groupingBy(ReviewImage::getReviewId,
                        Collectors.mapping(ReviewImage::url, Collectors.toList())));
    }

    // ===== 삭제 =====

    @Transactional
    public void deleteImage(Long reviewId, Long imageId, Long memberId) {
        findMyReviewForUpdate(reviewId, memberId);
        ReviewImage image = reviewImageRepository.findByIdAndReviewId(imageId, reviewId)
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_IMAGE_NOT_FOUND));
        reviewImageRepository.delete(image);

        // DB 삭제가 확정된 뒤에 저장소 파일도 지움
        String key = image.getLocation();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.deleteAfterRollback(key);
            }
        });
    }

    // ===== 도우미 =====

    // 내 리뷰이고, 수정 기간 안인지 확인하면서 잠금
    private Review findMyReviewForUpdate(Long reviewId, Long memberId) {
        Review review = reviewImageRepository.findReviewForUpdate(reviewId)
                .filter(found -> found.getMemberId().equals(memberId))
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));
        if (review.getCreatedAt().isBefore(OffsetDateTime.now().minusDays(EDIT_PERIOD_DAYS))) {
            throw new BusinessException(ReviewErrorCode.REVIEW_EDIT_PERIOD_PASSED);
        }
        return review;
    }

    // jpg, png, webp만 허용 (global은 GIF도 인식하므로 여기서 거름)
    private ImageFormat detectFormat(MultipartFile file) {
        return ImageFormat.detect(file)
                .filter(format -> format != ImageFormat.GIF)
                .orElseThrow(() -> new BusinessException(ReviewErrorCode.INVALID_REVIEW_IMAGE));
    }
}