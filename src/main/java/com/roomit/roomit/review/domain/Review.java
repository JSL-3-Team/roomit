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

@Entity
@Table(name = "review")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long id;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    // 별점 1~5
    @Column(nullable = false)
    private int score;

    // 리뷰 내용 (최대 500자, 별점만 남기면 null 가능)
    @Column(length = 500)
    private String comment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    // 마지막으로 바뀐 시각
    // - 리뷰 작성 시에는 @UpdateTimestamp가 자동으로 채움
    // - 삭제는 UPDATE 쿼리로 하므로 쿼리에서 직접 넣음
    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    // 삭제된 시각 (삭제 안 됐으면 null) - 소프트 삭제
    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    public static Review create(Long reservationId, Long branchId, Long memberId,
                                int score, String comment) {
        Review review = new Review();
        review.reservationId = reservationId;
        review.branchId = branchId;
        review.memberId = memberId;
        review.score = score;
        review.comment = comment;
        return review;
    }
}