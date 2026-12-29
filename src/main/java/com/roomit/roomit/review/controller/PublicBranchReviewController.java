package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.review.controller.dto.BranchReviewResponse;
import com.roomit.roomit.review.controller.dto.ReviewSummaryResponse;
import com.roomit.roomit.review.service.ReviewImageService;
import com.roomit.roomit.review.service.ReviewService;
import com.roomit.roomit.review.service.dto.ReviewWithAuthor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "지점 리뷰 (공개)", description = "로그인 없이 보는 지점 리뷰 목록, 평균 별점 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/branches/{branchId}/reviews")
public class PublicBranchReviewController {

    private final ReviewService reviewService;
    private final ReviewImageService reviewImageService;

    @Operation(summary = "지점 리뷰 목록 조회 (로그인 불필요)",
            description = "삭제된 리뷰는 제외, 최신순. 작성자 이름은 첫 글자만 보여 줌. "
                    + "mine은 항상 false. page는 0부터 시작")
    @GetMapping
    public ApiResponse<PageResponse<BranchReviewResponse>> findBranchReviews(
            @PathVariable("branchId") Long branchId,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {

        Page<ReviewWithAuthor> rows = reviewService.findBranchReviews(branchId, page, size);

        Map<Long, List<String>> images = reviewImageService.findUrls(
                rows.getContent().stream().map(row -> row.review().getId()).toList());

        // 로그인 정보가 없으므로 회원 번호는 null → mine = false
        Page<BranchReviewResponse> result = rows.map(row -> BranchReviewResponse.from(
                row, null, images.getOrDefault(row.review().getId(), List.of())));

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", PageResponse.from(result));
    }

    @Operation(summary = "지점 리뷰 요약 조회 (로그인 불필요)")
    @GetMapping("/summary")
    public ApiResponse<ReviewSummaryResponse> summarize(
            @PathVariable("branchId") Long branchId) {

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                ReviewSummaryResponse.from(reviewService.summarizeBranchReviews(branchId)));
    }
}