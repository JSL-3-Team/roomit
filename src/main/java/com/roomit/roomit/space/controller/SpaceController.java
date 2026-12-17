package com.roomit.roomit.space.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.space.controller.dto.AvailabilityResponse;
import com.roomit.roomit.space.controller.dto.SpaceCreateRequest;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.controller.dto.SpaceUpdateRequest;
import com.roomit.roomit.space.service.SpaceService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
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

    @GetMapping("/branches/{branchId}/spaces")
    // 지점에 있는 공간목록 조회
    public ApiResponse<List<SpaceInfo>> getSpaces(@PathVariable Long branchId) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", spaceService.getSpaces(branchId));
    }

    @PostMapping("/branches/{branchId}/spaces")
    // 지점에 새공간 등록
    public ResponseEntity<ApiResponse<SpaceInfo>> createSpace(
            @PathVariable Long branchId, @Valid @RequestBody SpaceCreateRequest request) {
        SpaceInfo data = spaceService.createSpace(branchId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "등록 성공했습니다.", data));
    }

    @GetMapping("/spaces/{spaceId}")
    public ApiResponse<SpaceInfo> getSpace(@PathVariable Long spaceId) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.", spaceService.getSpace(spaceId));
    }

    @GetMapping("/space/availability/{spaceId}")
    // 선택한 공간의 특정 날짜 예약 구간을 조회해 예약 불가 시간 표시용으로 반환.
    public ApiResponse<AvailabilityResponse> getAvailability(
            @PathVariable("spaceId") Long spaceId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                spaceService.getAvailability(spaceId, date));
    }

    @PutMapping("/spaces/{spaceId}")
    public ApiResponse<SpaceInfo> updateSpace(
            @PathVariable Long spaceId, @Valid @RequestBody SpaceUpdateRequest request) {
        return new ApiResponse<>(HttpStatus.OK, "수정에 성공했습니다.", spaceService.updateSpace(spaceId, request));
    }

    @DeleteMapping("/spaces/{spaceId}")
    // 삭제 처리 후 성공 상태를(204) 응답
    public ResponseEntity<Void> deleteSpace(@PathVariable Long spaceId) {
        spaceService.deleteSpace(spaceId);
        return ResponseEntity.noContent().build();
    }
}
