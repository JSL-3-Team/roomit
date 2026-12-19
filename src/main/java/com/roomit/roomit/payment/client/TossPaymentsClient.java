package com.roomit.roomit.payment.client;



import com.roomit.roomit.payment.client.dto.TossErrorResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@Component
public class TossPaymentsClient {

    private final RestClient restClient;

    public TossPaymentsClient(@Value("${toss.secret-key}") String secretKey){

        String encodedKey =
                Base64.getEncoder().encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));

        this.restClient = RestClient.builder()
                .baseUrl("https://api.tosspayments.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + encodedKey)
                .build();


    }

    public String confirm(String paymentKey, String orderId, Long amount){
        Map<String, Object> body = Map.of(
          "paymentKey", paymentKey,
          "orderId", orderId,
          "amount", amount
        );

        try {
            return restClient.post()
                    .uri("/v1/payments/confirm")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException e) {
            throw toTossException(e);
        }

    }
    public String cancel(String paymentKey, String cancelReason) {
        Map<String, Object> body = Map.of(
          "cancelReason", cancelReason
        );
        return restClient.post()
                .uri("/v1/payments/{paymentKey}/cancel", paymentKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
    }

    // 토스의 거절 응답에서 이류를 꺼내 전용 에러로 바꾸기
    private RuntimeException toTossException(HttpClientErrorException e) {
        TossErrorResponse error = e.getResponseBodyAs(TossErrorResponse.class);
        if (error == null || "ALREADY_PROCESSED_PAYMENT".equals(error.code())) {
            return e;
        }
        return new TossRejectedException(error.code(), error.message());
    }

}
