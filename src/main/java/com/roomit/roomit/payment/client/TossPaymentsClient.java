package com.roomit.roomit.payment.client;



import com.roomit.roomit.payment.client.dto.TossErrorResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

@Component
public class TossPaymentsClient {

    private final RestClient restClient;

    public TossPaymentsClient(@Value("${toss.secret-key}") String secretKey){

        String encodedKey =
                Base64.getEncoder().encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));

        // 연결은 3초, 답은 30초까지만 기다리기
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(30));

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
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
        } catch (RestClientException e) {
            throw new TossResultUnknownException(e);
        }

    }
    public String cancel(String paymentKey, String cancelReason) {
        Map<String, Object> body = Map.of(
          "cancelReason", cancelReason
        );
        // confirm과 같은 방식으로 "거절"과 "모름"을 나누기
        try {
            return restClient.post()
                    .uri("/v1/payments/{paymentKey}/cancel", paymentKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException e) {
            throw toTossException(e);
        } catch (RestClientException e) {
            throw new TossResultUnknownException(e);
        }
    }

    // 주문번호로 결제 상태 물어보기 (승인이나 환불 결과를 모를 때 사용)
    public String findByOrderId(String orderId) {
        try {
            return restClient.get()
                    .uri("/v1/payments/orders/{orderId}", orderId)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            // 조회까지 실패하면 여전히 결과를 모르는 상태
            throw new TossResultUnknownException(e);
        }
    }

    // 토스의 거절 응답에서 이유를 꺼내 전용 에러로 바꾸기
    private RuntimeException toTossException(HttpClientErrorException e) {
        TossErrorResponse error = e.getResponseBodyAs(TossErrorResponse.class);
        // "이미 처리됨"은 거절이 아님: 돈이 이미 나갔거나 환불됐을 수 있어서 "모름"으로 처리
        if (error == null
                || "ALREADY_PROCESSED_PAYMENT".equals(error.code())
                || "ALREADY_CANCELED_PAYMENT".equals(error.code())) {
            return new TossResultUnknownException(e);
        }
        return new TossRejectedException(error.code(), error.message());
    }

}
