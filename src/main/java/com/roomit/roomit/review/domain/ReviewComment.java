package com.roomit.roomit.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

// 리뷰 댓글: 리뷰 글쓴이와 그 지점 관리자가 주고받는 댓글
@Entity
@Table(name = "review_comment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "comment_id")
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    // 댓글을 쓴 회원 (리뷰 글쓴이 또는 지점 관리자)
    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(nullable = false, length = 500)
    private String content;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    // 마지막으로 바뀐 시각
    // - 작성 시에는 @UpdateTimestamp가 자동으로 채움
    // - 수정·삭제는 UPDATE 쿼리로 하므로 쿼리에서 직접 넣음
    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    // 삭제된 시각 (삭제 안 됐으면 null) - 소프트 삭제
    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    public static ReviewComment create(Long reviewId, Long memberId, String content) {
        ReviewComment comment = new ReviewComment();
        comment.reviewId = reviewId;
        comment.memberId = memberId;
        comment.content = content;
        return comment;
    }
}