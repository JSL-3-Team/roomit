package com.roomit.roomit.space.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.space.controller.dto.AvailabilityResponse;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.service.SpaceImageService;
import com.roomit.roomit.space.service.SpaceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class SpaceController {

    @Autowired
    private SpaceService spaceService;

    @Autowired
    private SpaceImageService spaceImageService;

    @GetMapping("/branches/{branchId}/spaces")
    // 지점에 있는 공간목록 조회
    public ApiResponse<List<SpaceInfo>> getSpaces(@PathVariable Long branchId) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", spaceService.getSpaces(branchId));
    }

    @GetMapping("/spaces/{spaceId}")
    public ApiResponse<SpaceInfo> getSpace(@PathVariable Long spaceId) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", spaceService.getSpace(spaceId));
    }

    // 공간 사진 파일 조회. 손님도 볼 수 있도록 로그인 없이 공개한다.
    @GetMapping("/spaces/{spaceId}/images/{imageId}")
    public ResponseEntity<InputStreamResource> getImage(
            @PathVariable Long spaceId,
            @PathVariable Long imageId) {
        var image = spaceImageService.download(spaceId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.response().contentType()))
                .contentLength(image.response().contentLength())
                .body(new InputStreamResource(image));
    }

    @GetMapping("/space/availability/{spaceId}")
    // 선택한 공간의 특정 날짜 예약 구간을 조회해 예약 불가 시간 표시용으로 반환.
    public ApiResponse<AvailabilityResponse> getAvailability(
            @PathVariable("spaceId") Long spaceId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                spaceService.getAvailability(spaceId, date));
    }

}
