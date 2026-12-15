package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.response.ApiResponse;
import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.member.controller.dto.MemberLoginRequest;
import com.roomit.roomit.member.controller.dto.MemberLoginResponse;
import com.roomit.roomit.member.controller.dto.MemberResponse;
import com.roomit.roomit.member.controller.dto.MemberSignupRequest;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "멤버", description = "회원가입 및 로그인 관련 API")
@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberController {
    private final MemberService memberService;
    private final JwtTokenService jwtTokenService;

    @Operation(
            summary = "회원가입",
            description = "회원 가입 시 이메일 인증이 선행 되어야 하며 인증 결과의 토큰을 활용, 비밀번호는 8자 이상, 특수문자를 포함 해야함"
    )
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<MemberResponse>> signup(@Valid @RequestBody MemberSignupRequest request) {
        MemberResponse data = MemberResponse.from(memberService.signup(
                request.email(), request.name(), request.password(), request.phoneNumber(), request.verificationToken()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(HttpStatus.CREATED, "회원가입에 성공했습니다.", data));
    }

    @Operation(summary = "로그인", description = "이메일과 비밀번호를 확인하고 회원 정보와 액세스 토큰을 반환")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<MemberLoginResponse>> login(@Valid @RequestBody MemberLoginRequest request) {
        Member member = memberService.login(request.email(), request.password());
        Jwt token = jwtTokenService.issueAccessToken(member.getId(), member.getRole().name());
        MemberLoginResponse data = MemberLoginResponse.from(member, token);
        return ResponseEntity.ok()
                .body(new ApiResponse<>(HttpStatus.OK, "로그인에 성공했습니다.", data));
    }

    @Operation(summary = "내 회원 정보 조회", security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MemberResponse>> me(@AuthenticationPrincipal Jwt jwt) {
        MemberResponse data = MemberResponse.from(memberService.getActiveMember(Long.parseLong(jwt.getSubject())));
        return ResponseEntity.ok(new ApiResponse<>(HttpStatus.OK, "회원 정보를 조회했습니다.", data));
    }
}
