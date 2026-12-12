package com.roomit.roomit.payment.domain;


import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Long id;

    @Column(name = "order_id", nullable = false, length = 64, unique = true)
    private String orderId;

    @Column(name = "payment_key", length = 200, unique = true)
    private String paymentKey;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentStatus status;

    @Column(name = "method", length = 30)
    private String method;

    @Column(name = "expired_at", nullable = false)
    private OffsetDateTime expiredAt;

    @Column(name = "easy_pay_provider", length = 50)
    private String easyPayProvider;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "fail_code", length = 100)
    private String failCode;

    @Column(name = "fail_message", length = 500)
    private String failMessage;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_response")
    private String rawResponse;

    public Payment(String orderId, Long reservationId, Long memberId, Long amount, OffsetDateTime expiredAt){
        this.orderId = orderId;
        this.reservationId = reservationId;
        this.memberId = memberId;
        this.amount = amount;
        this.expiredAt = expiredAt;
        this.status = PaymentStatus.READY;
    }

    public void startApproval(){
        if (this.status != PaymentStatus.READY) {
            throw new IllegalStateException("결제 준비 상태에서만 시작할 수 있습니다.");
        }
        this.status = PaymentStatus.IN_PROGRESS;
    }

    public void approve(String paymentKey, String method, String easyPayProvider,OffsetDateTime approvedAt, String rawResponse){
        if (this.status != PaymentStatus.IN_PROGRESS){
            throw new IllegalStateException("승인 처리 중인 결제만 완료할 수 있습니다.");
        }
        this.paymentKey = paymentKey;
        this.method = method;
        this.easyPayProvider = easyPayProvider;
        this.approvedAt = approvedAt;
        this.rawResponse = rawResponse;
        this.status = PaymentStatus.DONE;
    }

    public void fail(String failCode, String failMessage) {
        if (this.status != PaymentStatus.READY && this.status != PaymentStatus.IN_PROGRESS){
            throw new IllegalStateException("결제 준비 또는 승인 처리 중인 결제만 실패 처리할 수 있습니다");
        }
        this.failCode = failCode;
        this.failMessage = failMessage;
        this.status = PaymentStatus.FAILED;
    }

    public void expire() {
        if (this.status != PaymentStatus.READY) {
            throw new IllegalStateException("결제 준비 상태에서만 만료 처리를할 수 있습니다.");
        }
        this.status = PaymentStatus.EXPIRED;
    }

    public void startCancel() {
        if (this.status != PaymentStatus.DONE) {
            throw new IllegalStateException("결제 완료 상태에서만 취소를 시작할 수 있습니다.");
        }
        this.status = PaymentStatus.CANCEL_IN_PROGRESS;
    }

    public void cancel() {
        if (this.status != PaymentStatus.CANCEL_IN_PROGRESS) {
            throw new IllegalStateException("취소 처리 중인 결제만 취소 완료할 수 있습니다.");
        }
        this.status = PaymentStatus.CANCELED;
    }
}
