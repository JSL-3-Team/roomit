package com.roomit.roomit.global.config;

import com.roomit.roomit.global.security.AccessTokenDenylist;
import com.roomit.roomit.global.security.JwtConfig;
import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.global.security.MemberTokenVersionRepository;
import com.roomit.roomit.global.exception.GlobalErrorCode;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.repository.MemberRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@WebMvcTest(SecurityConfigTests.RoleTestController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtTokenService.class, SecurityConfigTests.RoleTestController.class})
class SecurityConfigTests {

    @MockitoBean
    private AccessTokenDenylist denylist;

    @MockitoBean
    private MemberRepository memberRepository;

    @MockitoBean
    private MemberTokenVersionRepository tokenVersions;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @ParameterizedTest
    @CsvSource({
            "ADMIN, /api/admin/members/42",
            "BRANCH_ADMIN, /api/branch-admin/branches/7",
            "USER, /api/user/member"
    })
    void authorizesMatchingAndInheritedRoles(MemberRole requiredRole, String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
        when(memberRepository.existsByIdAndState(42L, MemberState.ACTIVE)).thenReturn(true);

        for (MemberRole callerRole : MemberRole.values()) {
            String token = jwtTokenService.issueAccessToken(42L, callerRole.name(), 0L).getTokenValue();
            boolean hasRequiredRole = callerRole == requiredRole
                    || callerRole == MemberRole.ADMIN
                    || requiredRole == MemberRole.USER;
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().is(hasRequiredRole ? 200 : 403));
        }
    }

    @org.junit.jupiter.api.Test
    void reportsWhenTheTokenVersionChanged() throws Exception {
        when(memberRepository.existsByIdAndState(42L, MemberState.ACTIVE)).thenReturn(true);
        when(tokenVersions.get(42L)).thenReturn(1L);
        String oldToken = jwtTokenService.issueAccessToken(42L, MemberRole.USER.name(), 0L).getTokenValue();

        mockMvc.perform(get("/api/user/member").header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GlobalErrorCode.TOKEN_VERSION_CHANGED.getMessage()));
    }

    @RestController
    static class RoleTestController {

        @GetMapping({"/api/admin/members/42", "/api/branch-admin/branches/7", "/api/user/member"})
        String access() {
            return "ok";
        }
    }
}
