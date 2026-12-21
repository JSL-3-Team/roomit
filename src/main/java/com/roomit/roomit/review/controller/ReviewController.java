package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.review.controller.dto.ReviewCreateRequest;
import com.roomit.roomit.review.controller.dto.ReviewResponse;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "리뷰", description = "리뷰 작성, 조회, 삭제 API (로그인한 회원)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "리뷰 작성",
            description = "본인 예약 중 이용이 끝난 예약에만, 이용 종료 후 5일 안에 작성 가능. "
                    + "예약 하나에 리뷰 하나 (삭제한 뒤 다시 쓸 수 없음)",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping
    public ResponseEntity<ApiResponse<ReviewResponse>> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ReviewCreateRequest request) {

        Review saved = reviewService.create(
                currentMemberId(jwt), request.reservationId(), request.score(), request.comment());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "리뷰가 등록되었습니다.",
                        ReviewResponse.from(saved)));
    }

    // 토큰에서 로그인한 회원 번호 꺼내기 (ReservationController와 같은 방식)
    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}