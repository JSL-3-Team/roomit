package com.roomit.roomit.payment.domain;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class PaymentTests {

    // 승인 시작: 토스 승인 요청 직전, 중복 승인 막으려고 IN_PROGRESS로 잠금
    @Test
    @DisplayName("결제 준비 상태에서 승인을 시작하면 승인 처리 중이 된다")
    void startApproval_changesStatusToInProgress_whenReady() {
        Payment payment = new Payment("order-1", 1L, 2L, 10000L, OffsetDateTime.now().plusMinutes(10));

        payment.startApproval();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.IN_PROGRESS);
    }

    // 승인 완료: 토스 승인 성공 후 결제 완료 처리
    @Test
    @DisplayName("승인 처리 중인 결제를 승인하면 결제 완료가 된다.")
    void approve_changesStatusToDone_whenInProgress(){
        Payment payment = new Payment("order-1", 1L, 2L, 10000L, OffsetDateTime.now().plusMinutes(10));
        payment.startApproval();

        payment.approve("payment-key-1", "간편결제", "토스페이", OffsetDateTime.now(), "{}");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DONE);
        assertThat(payment.getPaymentKey()).isEqualTo("payment-key-1");

    }
    // 중복 승인 방지: 이미 완료된 결제는 다시 승인을 시작할 수 없음
    @Test
    @DisplayName("이미 완료된 결제는 승인을 다시 시작할 수 없다")
    void startApproval_throwsException_whenAlreadyDone() {
        Payment payment = new Payment("order-1", 1L, 2L, 10000L, OffsetDateTime.now().plusMinutes(10));
        payment.startApproval();
        payment.approve("payment-key-1", "간편결제", "토스페이", OffsetDateTime.now(), "{}");

        assertThatThrownBy(() -> payment.startApproval())
                .isInstanceOf(BusinessException.class)
                .hasMessage(PaymentErrorCode.PAYMENT_APPROVAL_NOT_ALLOWED.getMessage());
    }

    // 완료된 결제 보호: 돈이 나간 결제가 실패로 바뀌면 안 됨
    @Test
    @DisplayName("이미 완료된 결제는 실패 처리할 수 없다")
    void fail_throwsException_whenAlreadyDone() {
        Payment payment = new Payment("order-1", 1L, 2L, 10000L, OffsetDateTime.now().plusMinutes(10));
        payment.startApproval();
        payment.approve("payment-key-1", "간편결제", "토스페이", OffsetDateTime.now(), "{}");

        assertThatThrownBy(() -> payment.fail("REJECT_CARD_PAYMENT", "잔액이 부족합니다."))
                .isInstanceOf(BusinessException.class)
                .hasMessage(PaymentErrorCode.PAYMENT_FAIL_NOT_ALLOWED.getMessage());
    }
}
