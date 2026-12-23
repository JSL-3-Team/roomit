package com.roomit.roomit.review.repository;

import com.roomit.roomit.review.domain.ReviewComment;
import com.roomit.roomit.review.service.dto.ReviewCommentWithWriter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;

public interface ReviewCommentRepository extends JpaRepository<ReviewComment, Long> {

    // ===== 조회 =====

    // 리뷰 하나의 댓글 전부 (삭제 제외, 오래된 순)
    // 댓글과 쓴 사람(회원)을 한 번에 꺼냄 → 댓글마다 회원을 따로 조회하지 않음
    // left join: 혹시 회원 행이 없어도 댓글은 나오게
    @Query("""
            select new com.roomit.roomit.review.service.dto.ReviewCommentWithWriter(c, m.name, m.state)
            from ReviewComment c
            left join Member m on m.id = c.memberId
            where c.reviewId = :reviewId
              and c.deletedAt is null
            order by c.createdAt asc, c.id asc
            """)
    List<ReviewCommentWithWriter> findAllWithWriter(@Param("reviewId") Long reviewId);

    // ===== 수정 =====

    // 내 댓글 수정
    // 조건: 이 댓글 + 내가 씀 + 안 지워짐
    // 반환값: 1 = 수정 성공, 0 = 없거나 / 남의 댓글이거나 / 이미 지워짐
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ReviewComment c
            set c.content = :content,
                c.updatedAt = :now
            where c.id = :id
              and c.memberId = :memberId
              and c.deletedAt is null
            """)
    int updateMine(@Param("id") Long id,
                   @Param("memberId") Long memberId,
                   @Param("content") String content,
                   @Param("now") OffsetDateTime now);

    // ===== 삭제 =====

    // 내 댓글 소프트 삭제
    // 반환값: 1 = 삭제 성공, 0 = 없거나 / 남의 댓글이거나 / 이미 지워짐
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ReviewComment c
            set c.deletedAt = :now,
                c.updatedAt = :now
            where c.id = :id
              and c.memberId = :memberId
              and c.deletedAt is null
            """)
    int softDeleteMine(@Param("id") Long id,
                       @Param("memberId") Long memberId,
                       @Param("now") OffsetDateTime now);

    // 관리자용 댓글 소프트 삭제 (누가 쓴 댓글이든)
    // 반환값: 1 = 삭제 성공, 0 = 없거나 / 이미 지워짐
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ReviewComment c
            set c.deletedAt = :now,
                c.updatedAt = :now
            where c.id = :id
              and c.deletedAt is null
            """)
    int softDelete(@Param("id") Long id,
                   @Param("now") OffsetDateTime now);
}