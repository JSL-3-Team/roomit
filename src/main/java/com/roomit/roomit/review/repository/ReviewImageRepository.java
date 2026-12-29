package com.roomit.roomit.review.repository;

import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.domain.ReviewImage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReviewImageRepository extends JpaRepository<ReviewImage, Long> {

    // 리뷰 하나의 사진 (순서대로)
    List<ReviewImage> findByReviewIdOrderBySortOrderAscIdAsc(Long reviewId);

    // 리뷰 여러 개의 사진을 한 번에 (목록 조회용)
    List<ReviewImage> findByReviewIdInOrderBySortOrderAscIdAsc(Collection<Long> reviewIds);

    // 그 리뷰의 사진인지까지 확인하며 조회
    Optional<ReviewImage> findByIdAndReviewId(Long id, Long reviewId);

    // 사진을 올리는 동안 리뷰 행을 잠금
    // → 동시에 올려도 5장을 넘지 않게 한 명씩 처리
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from Review r
            where r.id = :reviewId
              and r.deletedAt is null
            """)
    Optional<Review> findReviewForUpdate(@Param("reviewId") Long reviewId);
}