package com.roomit.roomit.payment.service;


import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.payment.controller.dto.PaymentConfirmRequest;
import com.roomit.roomit.payment.controller.dto.PaymentPrepareRequest;
import com.roomit.roomit.payment.controller.dto.PaymentPrepareResponse;
import com.roomit.roomit.payment.domain.Payment;
import com.roomit.roomit.payment.domain.PaymentHistory;
import com.roomit.roomit.payment.domain.PaymentStatus;
import com.roomit.roomit.payment.exception.PaymentErrorCode;
import com.roomit.roomit.payment.repository.PaymentHistoryRepository;
import com.roomit.roomit.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;

    @Transactional
    public PaymentPrepareResponse prepare(PaymentPrepareRequest request) {
        Long amount = paymentRepository.findReservationTotalPrice(request.reservationId())
                .orElseThrow(() -> new BusinessException(PaymentErrorCode.RESERVATION_NOT_FOUND));

        String orderId = UUID.randomUUID().toString();

        OffsetDateTime expiredAt = OffsetDateTime.now().plusMinutes(10);
        Payment payment = new Payment(orderId, request.reservationId(), request.memberId(), amount, expiredAt);

        paymentRepository.save(payment);

        PaymentHistory history = new PaymentHistory(payment.getId(), null, PaymentStatus.READY, "PAYMENT_PREPARED", null);
        paymentHistoryRepository.save(history);



        return PaymentPrepareResponse.from(payment);
    }

    @Transactional
    public void confirm(PaymentConfirmRequest request) {

    }

}
