package com.roomit.roomit.branch.controller;

import com.roomit.roomit.branch.controller.dto.BranchPageResponse;
import com.roomit.roomit.branch.controller.dto.BranchSearchResult;
import com.roomit.roomit.branch.service.BranchService;
import com.roomit.roomit.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/branches/search")
@Tag(name = "지점 검색", description = "등록된 지점을 키워드, 위치, 예약 가능 여부로 검색하는 API")
public class BranchSearchController {
    private final BranchService branchService;

    public BranchSearchController(BranchService branchService) {
        this.branchService = branchService;
    }

    // 등록된 지점 중에서 검색 조건에 맞는 지점을 찾아 페이지별로 보여준다.
    @GetMapping
    @Operation(summary = "등록 지점 검색", description = "지점명·주소 키워드, 기준 좌표와 반경, 예약 가능 여부로 검색합니다. 거리순 또는 반경 검색에는 위도와 경도를 함께 입력해야 합니다. 페이지 번호는 0부터 시작하며 페이지 크기는 최대 100입니다.")
    public ApiResponse<BranchPageResponse<BranchSearchResult>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(defaultValue = "false") boolean reservableOnly,
            @RequestParam(defaultValue = "DEFAULT") String sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        // 페이지는 0부터 시작하고, 한 번에 최대 100개[요청과다 방지]까지 조회한다.
        return new ApiResponse<>(HttpStatus.OK, "조회에 성공했습니다.",
                BranchPageResponse.from(branchService.search(keyword, latitude, longitude,
                        radiusKm, reservableOnly, sort, page, size)));
    }
}
