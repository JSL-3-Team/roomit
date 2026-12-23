package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.review.controller.dto.ReviewCommentRequest;
import com.roomit.roomit.review.controller.dto.ReviewCommentResponse;
import com.roomit.roomit.review.controller.dto.ReviewCommentSavedResponse;
import com.roomit.roomit.review.domain.ReviewComment;
import com.roomit.roomit.review.service.ReviewCommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "리뷰 댓글", description = "리뷰 글쓴이와 지점 관리자가 주고받는 댓글 API (로그인한 회원)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user")
public class ReviewCommentController {

    private final ReviewCommentService reviewCommentService;

    @Operation(summary = "리뷰 댓글 목록 조회",
            description = "삭제된 댓글 제외, 오래된 순으로 전부. 로그인한 회원 누구나 조회 가능. "
                    + "writerType: AUTHOR(리뷰 글쓴이, 이름 가림) / BRANCH_ADMIN(지점 관리자, 지점 이름). "
                    + "mine = 로그인한 회원이 쓴 댓글인지",
            security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/reviews/{reviewId}/comments")
    public ApiResponse<List<ReviewCommentResponse>> findComments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") Long reviewId) {

        List<ReviewCommentResponse> result = ReviewCommentResponse.listOf(
                reviewCommentService.findComments(reviewId), currentMemberId(jwt));

        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", result);
    }

    @Operation(summary = "리뷰 댓글 작성",
            description = "리뷰 글쓴이 또는 그 리뷰 지점의 관리자만 작성 가능 (그 외 403). "
                    + "삭제된 리뷰면 404",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/reviews/{reviewId}/comments")
    public ResponseEntity<ApiResponse<ReviewCommentSavedResponse>> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") Long reviewId,
            @Valid @RequestBody ReviewCommentRequest request) {

        ReviewComment saved = reviewCommentService.create(reviewId, currentMemberId(jwt), request.content());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "댓글이 등록되었습니다.",
                        ReviewCommentSavedResponse.from(saved)));
    }

    @Operation(summary = "내 댓글 수정",
            description = "본인 댓글만 수정 가능 (다른 회원의 댓글, 삭제된 댓글이면 404). 기간 제한 없음",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PatchMapping("/review-comments/{commentId}")
    public ApiResponse<ReviewCommentSavedResponse> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("commentId") Long commentId,
            @Valid @RequestBody ReviewCommentRequest request) {

        ReviewComment updated = reviewCommentService.update(commentId, currentMemberId(jwt), request.content());

        return new ApiResponse<>(HttpStatus.OK, "댓글이 수정되었습니다.",
                ReviewCommentSavedResponse.from(updated));
    }

    @Operation(summary = "내 댓글 삭제",
            description = "본인 댓글만 삭제 가능 (다른 회원의 댓글이면 404)",
            security = @SecurityRequirement(name = "bearerAuth"))
    @DeleteMapping("/review-comments/{commentId}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("commentId") Long commentId) {

        reviewCommentService.deleteMyComment(commentId, currentMemberId(jwt));
        return new ApiResponse<>(HttpStatus.OK, "댓글이 삭제되었습니다.", null);
    }

    // 토큰에서 로그인한 회원 번호 꺼내기 (ReviewController와 같은 방식)
    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}