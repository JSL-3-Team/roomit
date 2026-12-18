package com.roomit.roomit.payment.scheduler;

import com.roomit.roomit.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentExpiredScheduler {

    private final PaymentService  paymentService;


    @Scheduled(fixedDelay = 60_000)
    public void expireOverduePayments() {
        int count = paymentService.expireOverduePayments();
        if (count > 0) {
            log.info("결제 만료 처리: {}건", count);
        }
    }


}
