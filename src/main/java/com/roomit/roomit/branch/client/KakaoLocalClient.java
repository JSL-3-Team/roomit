package com.roomit.roomit.branch.client;

import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.global.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.List;

@Component
public class KakaoLocalClient {

    private final RestClient restClient;

    public KakaoLocalClient(@Value("${kakao.secret-key:}") String secretKey) {
        // 카카오 Local API는 서버에서 REST API 키로 인증
        this.restClient = RestClient.builder()
                .baseUrl("https://dapi.kakao.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "KakaoAK " + secretKey)
                .build();
    }

    public Coordinates findCoordinates(String address) {
        try {
            // 검색된 주소 중 첫 번째 주소의 좌표를 사용
            AddressSearchResponse response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v2/local/search/address.json")
                            .queryParam("query", address)
                            .build())
                    .retrieve()
                    .body(AddressSearchResponse.class);

            if (response == null || response.documents() == null || response.documents().isEmpty()) {
                throw new BusinessException(BranchErrorCode.ADDRESS_NOT_FOUND);
            }

            AddressDocument document = response.documents().getFirst();
            // Kakao returns x as longitude and y as latitude.
            return new Coordinates(new BigDecimal(document.y()), new BigDecimal(document.x()));
        } catch (BusinessException exception) {
            throw exception;
        } catch (RestClientException | NumberFormatException exception) {
            throw new BusinessException(BranchErrorCode.KAKAO_ADDRESS_LOOKUP_FAILED);
        }
    }

    public record Coordinates(BigDecimal latitude, BigDecimal longitude) {}

    private record AddressSearchResponse(List<AddressDocument> documents) {}

    private record AddressDocument(String x, String y) {}
}
