package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.response.PageResponse;
import com.roomit.roomit.member.controller.dto.MemberResponse;
import com.roomit.roomit.member.controller.dto.MemberSearchField;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원 관리 (관리자)", description = "전체 관리자용 회원 조회 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/members")
public class AdminMemberController {

    private final MemberService memberService;

    @Operation(summary = "회원 목록 조회",
            description = "field로 검색 기준(NAME, EMAIL, PHONE_NUMBER)을 지정하고 keyword와 회원 상태로 검색합니다. "
                    + "field를 생략하면 이름, 이메일, 전화번호에서 검색합니다.")
    @GetMapping
    public ApiResponse<PageResponse<MemberResponse>> getMembers(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "field", required = false) MemberSearchField field,
            @RequestParam(name = "state", required = false) MemberState state,
            @RequestParam(name = "page", defaultValue = Pagination.DEFAULT_PAGE) int page,
            @RequestParam(name = "size", defaultValue = Pagination.DEFAULT_SIZE) int size) {
        Page<MemberResponse> members = memberService.searchMembers(keyword, field, state, page, size)
                .map(MemberResponse::from);
        return new ApiResponse<>(HttpStatus.OK, "회원 목록을 조회했습니다.", PageResponse.from(members));
    }

    @Operation(summary = "회원 단건 조회", description = "회원 ID로 조회합니다. 존재하지 않는 ID는 404를 반환합니다.")
    @GetMapping("/{memberId}")
    public ApiResponse<MemberResponse> getMember(@PathVariable("memberId") long memberId) {
        MemberResponse member = MemberResponse.from(memberService.getMemberById(memberId));
        return new ApiResponse<>(HttpStatus.OK, "회원 정보를 조회했습니다.", member);
    }
}
