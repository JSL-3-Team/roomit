package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.review.service.ReviewCommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 리뷰 댓글", description = "관리자 리뷰 댓글 관리 API (ADMIN)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/review-comments")
public class AdminReviewCommentController {

    private final ReviewCommentService reviewCommentService;

    @Operation(summary = "댓글 삭제 (관리자)",
            description = "누가 쓴 댓글이든 삭제 가능. 없거나 이미 삭제된 댓글이면 404",
            security = @SecurityRequirement(name = "bearerAuth"))
    @DeleteMapping("/{commentId}")
    public ApiResponse<Void> delete(@PathVariable("commentId") Long commentId) {

        reviewCommentService.deleteByAdmin(commentId);
        return new ApiResponse<>(HttpStatus.OK, "댓글이 삭제되었습니다.", null);
    }
}