package com.roomit.roomit.payment.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "payment_cancel")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentCancel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_cancel_id")
    private Long id;

    @Column(name = "payment_id", nullable = false, unique = true)
    private Long paymentId;

    @Column(name = "transaction_key", nullable = false, length = 64, unique = true)
    private String transactionKey;

    @Column(name = "cancel_amount", nullable = false)
    private Long cancelAmount;

    @Column(name = "cancel_reason", nullable = false, length = 200)
    private String cancelReason;

    @Column(name = "canceled_at", nullable = false)
    private OffsetDateTime canceledAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_response")
    private String rawResponse;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;


    public PaymentCancel(Long paymentId, String transactionKey, Long cancelAmount,
                         String cancelReason, OffsetDateTime canceledAt, String rawResponse) {
        this.paymentId = paymentId;
        this.transactionKey = transactionKey;
        this.cancelAmount = cancelAmount;
        this.cancelReason = cancelReason;
        this.canceledAt = canceledAt;
        this.rawResponse = rawResponse;
    }



}
