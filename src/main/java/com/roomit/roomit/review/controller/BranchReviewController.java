package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.review.controller.dto.BranchReviewResponse;
import com.roomit.roomit.review.controller.dto.ReviewSummaryResponse;
import com.roomit.roomit.review.service.ReviewImageService;
import com.roomit.roomit.review.service.ReviewService;
import com.roomit.roomit.review.service.dto.ReviewWithAuthor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "지점 리뷰", description = "지점별 리뷰 목록, 평균 별점 조회 API (로그인한 회원)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/branches/{branchId}/reviews")
public class BranchReviewController {

    private final ReviewService reviewService;
    private final ReviewImageService reviewImageService;

    @Operation(summary = "지점 리뷰 목록 조회",
            description = "삭제된 리뷰는 제외, 최신순. 작성자 이름은 첫 글자만 보여 줌(예: 홍**). "
                    + "mine = 로그인한 회원이 쓴 리뷰인지. page는 0부터 시작",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping
    public ApiResponse<PageResponse<BranchReviewResponse>> findBranchReviews(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("branchId") Long branchId,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {

        Long memberId = currentMemberId(jwt);
        Page<ReviewWithAuthor> rows = reviewService.findBranchReviews(branchId, page, size);

        // 이 페이지 리뷰들의 사진을 한 번에 조회 (리뷰마다 따로 조회하지 않음)
        Map<Long, List<String>> images = reviewImageService.findUrls(
                rows.getContent().stream().map(row -> row.review().getId()).toList());

        Page<BranchReviewResponse> result = rows.map(row -> BranchReviewResponse.from(
                row, memberId, images.getOrDefault(row.review().getId(), List.of())));

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }

    @Operation(summary = "지점 리뷰 요약 조회",
            description = "삭제된 리뷰는 제외한 평균 별점(소수 첫째 자리)과 리뷰 수. 리뷰가 없으면 0.0, 0",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/summary")
    public ApiResponse<ReviewSummaryResponse> summarize(
            @PathVariable("branchId") Long branchId) {

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                ReviewSummaryResponse.from(reviewService.summarizeBranchReviews(branchId)));
    }

    // 토큰에서 로그인한 회원 번호 꺼내기 (ReservationController와 같은 방식)
    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}