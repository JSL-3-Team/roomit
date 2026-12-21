package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 리뷰", description = "관리자 리뷰 관리 API (ADMIN)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reviews")
public class AdminReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "리뷰 삭제 (관리자)",
            description = "누구의 리뷰든 삭제 가능. 리뷰에 달린 댓글도 함께 삭제됨. "
                    + "없거나 이미 삭제된 리뷰면 404",
            security = @SecurityRequirement(name = "bearerAuth"))
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") Long id) {

        reviewService.deleteByAdmin(id);
        return new ApiResponse<>(HttpStatus.OK, "리뷰가 삭제되었습니다.", null);
    }
}