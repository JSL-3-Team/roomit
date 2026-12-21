package com.roomit.roomit.review.repository;

import com.roomit.roomit.review.domain.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    // 이 예약에 리뷰를 쓴 적이 있는지 (지운 리뷰도 포함 → 삭제 후 재작성 불가)
    boolean existsByReservationId(Long reservationId);

    // 삭제 안 된 리뷰 한 건 조회
    Optional<Review> findByIdAndDeletedAtIsNull(Long id);

    // 본인 리뷰 소프트 삭제
    // 조건: 내 리뷰 + 아직 안 지워짐
    // 반환값: 1 = 삭제 성공, 0 = 없거나 / 남의 리뷰거나 / 이미 지워짐
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Review r
            set r.deletedAt = :now,
                r.updatedAt = :now
            where r.id = :id
              and r.memberId = :memberId
              and r.deletedAt is null
            """)
    int softDeleteMine(@Param("id") Long id,
                       @Param("memberId") Long memberId,
                       @Param("now") OffsetDateTime now);

    // 관리자용 리뷰 소프트 삭제 (누구 리뷰든)
    // 반환값: 1 = 삭제 성공, 0 = 없거나 / 이미 지워짐
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Review r
            set r.deletedAt = :now,
                r.updatedAt = :now
            where r.id = :id
              and r.deletedAt is null
            """)
    int softDelete(@Param("id") Long id,
                   @Param("now") OffsetDateTime now);

    // 리뷰에 달린 댓글 전부 소프트 삭제 (리뷰 삭제할 때 같이)
    // 댓글 엔티티는 6단계에서 만들 거라 지금은 SQL로 직접 씀
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            update review_comment
            set deleted_at = :now,
                updated_at = :now
            where review_id = :reviewId
              and deleted_at is null
            """, nativeQuery = true)
    int softDeleteCommentsByReviewId(@Param("reviewId") Long reviewId,
                                     @Param("now") OffsetDateTime now);
}