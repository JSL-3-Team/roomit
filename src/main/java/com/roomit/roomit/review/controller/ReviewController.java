package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.review.controller.dto.ReviewCreateRequest;
import com.roomit.roomit.review.controller.dto.ReviewResponse;
import com.roomit.roomit.review.controller.dto.ReviewUpdateRequest;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.service.ReviewImageService;
import com.roomit.roomit.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "리뷰", description = "리뷰 작성, 조회, 수정, 삭제 API (로그인한 회원)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/reviews")
public class ReviewController {

    private final ReviewService reviewService;
    private final ReviewImageService reviewImageService;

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

    @Operation(summary = "내 리뷰 목록 조회",
            description = "삭제한 리뷰는 제외, 최신순. page는 0부터 시작",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping
    public ApiResponse<PageResponse<ReviewResponse>> findMyReviews(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {

        Page<Review> reviews = reviewService.findMyReviews(currentMemberId(jwt), page, size);

        Map<Long, List<String>> images = reviewImageService.findUrls(
                reviews.getContent().stream().map(Review::getId).toList());

        Page<ReviewResponse> result = reviews.map(review -> ReviewResponse.from(
                review, images.getOrDefault(review.getId(), List.of())));

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }

    @Operation(summary = "내 리뷰 수정",
            description = "본인 리뷰만, 작성 후 5일 안에 별점과 내용을 수정 가능 (통째로 바꿈). "
                    + "내용을 비워서 보내면 별점만 남음. 다른 회원의 리뷰나 삭제된 리뷰면 404",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PatchMapping("/{id}")
    public ApiResponse<ReviewResponse> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long id,
            @Valid @RequestBody ReviewUpdateRequest request) {

        Review updated = reviewService.update(
                id, currentMemberId(jwt), request.score(), request.comment());

        List<String> images = reviewImageService.findUrls(List.of(id))
                .getOrDefault(id, List.of());

        return new ApiResponse<>(HttpStatus.OK, "리뷰가 수정되었습니다.",
                ReviewResponse.from(updated, images));
    }

    @Operation(summary = "내 리뷰 삭제",
            description = "본인 리뷰만 삭제 가능 (다른 회원의 리뷰면 404). "
                    + "리뷰에 달린 댓글도 함께 삭제되며, 삭제한 예약에는 리뷰를 다시 쓸 수 없음",
            security = @SecurityRequirement(name = "bearerAuth"))
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") Long id) {

        reviewService.deleteMyReview(id, currentMemberId(jwt));
        return new ApiResponse<>(HttpStatus.OK, "리뷰가 삭제되었습니다.", null);
    }

    // 토큰에서 로그인한 회원 번호 꺼내기 (ReservationController와 같은 방식)
    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}