package com.roomit.roomit.review.controller;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.review.domain.ReviewImage;
import com.roomit.roomit.review.service.ReviewImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Tag(name = "리뷰 사진", description = "리뷰 사진 올리기, 보기, 삭제 API")
@RestController
@RequiredArgsConstructor
public class ReviewImageController {

    private final ReviewImageService reviewImageService;

    @Operation(summary = "리뷰 사진 올리기",
            description = "본인 리뷰만, 작성 후 5일 안에, 최대 5장 (jpg, png, webp)",
            security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping(value = "/api/user/reviews/{reviewId}/images",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<List<String>>> addImages(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") Long reviewId,
            @RequestPart("files") List<MultipartFile> files) {

        List<String> urls = reviewImageService.addImages(reviewId, currentMemberId(jwt), files)
                .stream().map(ReviewImage::url).toList();

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "리뷰 사진이 등록되었습니다.", urls));
    }

    // 지점 사진처럼 로그인 없이 열리는 주소 (<img> 태그에서 바로 사용)
    @Operation(summary = "리뷰 사진 보기")
    @GetMapping("/api/reviews/{reviewId}/images/{imageId}")
    public ResponseEntity<InputStreamResource> getImage(
            @PathVariable("reviewId") Long reviewId,
            @PathVariable("imageId") Long imageId) {

        var image = reviewImageService.download(reviewId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.response().contentType()))
                .contentLength(image.response().contentLength())
                .body(new InputStreamResource(image));
    }

    @Operation(summary = "리뷰 사진 삭제",
            description = "본인 리뷰의 사진만, 작성 후 5일 안에",
            security = @SecurityRequirement(name = "bearerAuth"))
    @DeleteMapping("/api/user/reviews/{reviewId}/images/{imageId}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") Long reviewId,
            @PathVariable("imageId") Long imageId) {

        reviewImageService.deleteImage(reviewId, imageId, currentMemberId(jwt));
        return new ApiResponse<>(HttpStatus.OK, "리뷰 사진이 삭제되었습니다.", null);
    }

    // 토큰에서 로그인한 회원 번호 꺼내기 (다른 리뷰 컨트롤러와 같은 방식)
    private Long currentMemberId(Jwt jwt) {
        if (jwt == null) {
            throw new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED);
        }
        return Long.parseLong(jwt.getSubject());
    }
}