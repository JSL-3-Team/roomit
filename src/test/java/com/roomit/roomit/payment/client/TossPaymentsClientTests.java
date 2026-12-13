package com.roomit.roomit.payment.client;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.client.HttpClientErrorException;

@Disabled("토스 서버에 직접 요청하는 수동 확인용")
@SpringBootTest
public class TossPaymentsClientTests {


    @Autowired
    TossPaymentsClient tossPaymentsClient;

    @Test
    @DisplayName("가짜 paymentKey로 요청 후 에러 응답")
    void confirmWithFakePaymentKey() {
        try {
            String response = tossPaymentsClient.confirm("fake_payment_key", "ORDER-TEST-001", 15000L);
            System.out.println("토스 응답: " + response);
        } catch (HttpClientErrorException e) {
            System.out.println("상태 코드: " + e.getStatusCode());
            System.out.println("토스 응답: " + e.getResponseBodyAsString());
        }
    }

}
