package com.roomit.roomit.reservation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "reservation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "space_id", nullable = false)
    private Long spaceId;

    @Column(name = "start_at", nullable = false)
    private OffsetDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private OffsetDateTime endAt;

    @Column(nullable = false)
    private int headcount;

    @Column(length = 255)
    private String memo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "price_per_hour", nullable = false)
    private long pricePerHour;

    @Column(name = "total_price", nullable = false)
    private long totalPrice;

    // 취소된 시각 (취소 안 됐으면 null)
    @Column(name = "canceled_at")
    private OffsetDateTime canceledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    // 마지막으로 바뀐 시각
    // - 엔티티로 저장할 때(예약 생성)는 @UpdateTimestamp가 자동으로 채움
    // - 상태 변경은 UPDATE 쿼리로 하므로 쿼리에서 직접 넣음
    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public static Reservation createPending(Long memberId, Long spaceId,
                                            OffsetDateTime startAt, OffsetDateTime endAt,
                                            int headcount, String memo,
                                            long pricePerHour, long totalPrice) {
        Reservation r = new Reservation();
        r.memberId = memberId;
        r.spaceId = spaceId;
        r.startAt = startAt;
        r.endAt = endAt;
        r.headcount = headcount;
        r.memo = memo;
        r.pricePerHour = pricePerHour;
        r.totalPrice = totalPrice;
        r.status = ReservationStatus.PENDING_PAYMENT;
        r.expiresAt = OffsetDateTime.now().plusMinutes(10);
        return r;
    }
}