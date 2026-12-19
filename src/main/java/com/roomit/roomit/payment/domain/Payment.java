package com.roomit.roomit.payment.domain;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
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

    public void validateOwner(Long memberId) {
        if (!this.memberId.equals(memberId)) {
            throw new BusinessException(PaymentErrorCode.NOT_PAYMENT_OWNER);
        }
    }

    public void startApproval(){
        if (this.status != PaymentStatus.READY) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_APPROVAL_NOT_ALLOWED);
        }
        this.status = PaymentStatus.IN_PROGRESS;
    }

    public void approve(String paymentKey, String method, String easyPayProvider,OffsetDateTime approvedAt, String rawResponse){
        if (this.status != PaymentStatus.IN_PROGRESS){
            throw new BusinessException(PaymentErrorCode.PAYMENT_COMPLETION_NOT_ALLOWED);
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
            throw new BusinessException(PaymentErrorCode.PAYMENT_FAIL_NOT_ALLOWED);
        }
        this.failCode = failCode;
        this.failMessage = failMessage;
        this.status = PaymentStatus.FAILED;
    }

    public void expire() {
        if (this.status != PaymentStatus.READY) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_EXPIRE_NOT_ALLOWED);
        }
        this.status = PaymentStatus.EXPIRED;
    }

    public void startCancel() {
        if (this.status != PaymentStatus.DONE) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_CANCEL_NOT_ALLOWED);
        }
        this.status = PaymentStatus.CANCEL_IN_PROGRESS;
    }

    public void cancel() {
        if (this.status != PaymentStatus.CANCEL_IN_PROGRESS) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_CANCEL_COMPLETION_NOT_ALLOWED);
        }
        this.status = PaymentStatus.CANCELED;
    }

    // 토스가 환불을 거절함: 돈이 안 돌아갔으니 결제 완료(DONE) 상태로 되돌리기
    public void failCancel() {
        if (this.status != PaymentStatus.CANCEL_IN_PROGRESS) {
            throw new BusinessException(PaymentErrorCode.PAYMENT_CANCEL_COMPLETION_NOT_ALLOWED);
        }
        this.status = PaymentStatus.DONE;
    }
}
