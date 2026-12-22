package com.roomit.roomit.review.repository;

import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.service.dto.ReviewSummary;
import com.roomit.roomit.review.service.dto.ReviewWithAuthor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    // ===== 조회 =====

    // 내 리뷰 목록 (삭제 제외, 정렬은 Pageable로 넘김)
    Page<Review> findByMemberIdAndDeletedAtIsNull(Long memberId, Pageable pageable);

    // 지점 리뷰 목록 (삭제 제외, 최신순)
    // 리뷰와 작성자(회원)를 한 번에 꺼냄 → 리뷰마다 회원을 따로 조회하지 않음
    // left join: 혹시 회원 행이 없어도 리뷰는 나오게
    @Query(value = """
            select new com.roomit.roomit.review.service.dto.ReviewWithAuthor(r, m.name, m.state)
            from Review r
            left join Member m on m.id = r.memberId
            where r.branchId = :branchId
              and r.deletedAt is null
            order by r.createdAt desc, r.id desc
            """,
            countQuery = """
            select count(r)
            from Review r
            where r.branchId = :branchId
              and r.deletedAt is null
            """)
    Page<ReviewWithAuthor> findBranchReviews(@Param("branchId") Long branchId, Pageable pageable);

    // 지점 리뷰 요약: 평균 별점, 리뷰 수 (삭제 제외)
    // 리뷰가 하나도 없으면 평균은 null, 개수는 0
    @Query("""
            select new com.roomit.roomit.review.service.dto.ReviewSummary(avg(r.score), count(r))
            from Review r
            where r.branchId = :branchId
              and r.deletedAt is null
            """)
    ReviewSummary summarizeByBranchId(@Param("branchId") Long branchId);

    // ===== 수정 =====

    // 본인 리뷰 수정 (별점 + 내용)
    // 조건: 내 리뷰 + 안 지워짐 + 작성 시각이 editableFrom 이후 (= 작성 후 5일 안)
    // 반환값: 1 = 수정 성공, 0 = 조건에 안 맞음 (이유는 서비스에서 다시 확인)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Review r
            set r.score = :score,
                r.comment = :comment,
                r.updatedAt = :now
            where r.id = :id
              and r.memberId = :memberId
              and r.deletedAt is null
              and r.createdAt >= :editableFrom
            """)
    int updateMine(@Param("id") Long id,
                   @Param("memberId") Long memberId,
                   @Param("score") int score,
                   @Param("comment") String comment,
                   @Param("now") OffsetDateTime now,
                   @Param("editableFrom") OffsetDateTime editableFrom);

    // ===== 삭제 =====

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
    // 댓글 엔티티는 댓글 기능에서 만들 거라 지금은 SQL로 직접 씀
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