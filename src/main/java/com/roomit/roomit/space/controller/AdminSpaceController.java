package com.roomit.roomit.space.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.space.controller.dto.SpaceCreateRequest;
import com.roomit.roomit.space.controller.dto.SpaceInfo;
import com.roomit.roomit.space.controller.dto.SpaceUpdateRequest;
import com.roomit.roomit.space.service.SpaceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// SecurityConfig의 /api/admin/** 규칙 사용 ADMIN만 접근 가능
@RestController
@RequestMapping("/api/admin")
public class AdminSpaceController {
    private final SpaceService spaceService;

    public AdminSpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    // 지점에 공간을 등록
    @PostMapping("/branches/{branchId}/spaces")
    public ResponseEntity<ApiResponse<SpaceInfo>> createSpace(
            @PathVariable Long branchId, @Valid @RequestBody SpaceCreateRequest request) {
        SpaceInfo data = spaceService.createSpace(branchId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "등록 성공했습니다.", data));
    }

    // 공간 이름, 수용 인원, 시간당 가격과 이용 상태를 수정
    @PutMapping("/spaces/{spaceId}")
    public ApiResponse<SpaceInfo> updateSpace(
            @PathVariable Long spaceId, @Valid @RequestBody SpaceUpdateRequest request) {
        return new ApiResponse<>(HttpStatus.OK, "수정에 성공했습니다.",
                spaceService.updateSpace(spaceId, request));
    }

    // 삭제 시각만 기록하는 Soft Delete를 수행
    @DeleteMapping("/spaces/{spaceId}")
    public ResponseEntity<Void> deleteSpace(@PathVariable Long spaceId) {
        spaceService.deleteSpace(spaceId);
        return ResponseEntity.noContent().build();
    }
}
