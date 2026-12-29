package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.config.PasswordConfig;
import com.roomit.roomit.global.config.SecurityConfig;
import com.roomit.roomit.global.exception.GlobalErrorCode;
import com.roomit.roomit.global.security.AccessTokenDenylist;
import com.roomit.roomit.global.security.JwtConfig;
import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.global.security.MemberTokenVersionRepository;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.member.repository.RefreshTokenRepository;
import com.roomit.roomit.member.service.EmailVerificationService;
import com.roomit.roomit.member.service.MemberService;
import com.roomit.roomit.member.service.MemberTokenService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({MemberAuthController.class, MemberProfileController.class})
@Import({MemberService.class, MemberTokenService.class, PasswordConfig.class, SecurityConfig.class,
        JwtConfig.class, JwtTokenService.class})
class MemberLoginTests {

    private static final String PROFILE_URL = "/api/user/member/profile";

    private static final long MEMBER_ID = 42L;
    private static final String EMAIL = "member@example.com";
    private static final String PASSWORD = "correct-password!";
    private static final String REFRESH_COOKIE = "__Secure-roomit-refresh";

    @MockitoBean
    private MemberRepository memberRepository;

    @MockitoBean
    private EmailVerificationService emailVerificationService;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @MockitoBean
    private AccessTokenDenylist accessTokenDenylist;

    @MockitoBean
    private MemberTokenVersionRepository tokenVersions;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private MemberService memberService;

    @ParameterizedTest
    @EnumSource(MemberRole.class)
    void returnsMemberAndAccessTokenAndAcceptsItForProfileLookup(MemberRole role) throws Exception {
        Member member = registerMember(PASSWORD);
        ReflectionTestUtils.setField(member, "role", role);

        String token = accessToken();
        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(MEMBER_ID))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void updatesProvidedProfileFieldsForTheAuthenticatedMember() throws Exception {
        Member member = registerMember(PASSWORD);
        member.updateProfile(null, "010-1111-2222");
        String token = accessToken();

        mockMvc.perform(patch(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","name":"새 이름"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.data.id").value(MEMBER_ID))
                .andExpect(jsonPath("$.data.name").value("새 이름"))
                .andExpect(jsonPath("$.data.phoneNumber").value("010-1111-2222"));
        verify(memberRepository).findByIdForUpdate(MEMBER_ID);
    }

    @Test
    void changesPasswordWithTheProfileAndKeepsTheCurrentLogin() throws Exception {
        registerMember(PASSWORD);
        String newPassword = "different-password!";
        String token = accessToken();

        mockMvc.perform(patch(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s","name":"새 이름"}
                                """.formatted(PASSWORD, newPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("새 이름"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        expectLoginFailure(PASSWORD);
        login(newPassword).andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidOrUnchangedNewPasswordWithoutUpdatingTheProfile() throws Exception {
        Member member = registerMember(PASSWORD);
        String token = accessToken();

        for (String newPassword : new String[]{"invalid", PASSWORD}) {
            mockMvc.perform(patch(PROFILE_URL)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"currentPassword":"%s","newPassword":"%s","name":"새 이름"}
                                    """.formatted(PASSWORD, newPassword)))
                    .andExpect(status().isBadRequest())
                    .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        }
        assertEquals("Member", member.getName());
    }

    @Test
    void rejectsBlankProfileFields() throws Exception {
        registerMember(PASSWORD);
        String token = accessToken();

        mockMvc.perform(patch(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","phoneNumber":" "}
                                """.formatted(PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.errors[0].field").value("phoneNumber"));
    }

    @Test
    void withdrawalExpiresTheCookieAndBlocksAccessLoginAndRefresh() throws Exception {
        Member member = registerMember(PASSWORD);
        MockHttpServletResponse login = loginResponse();
        Cookie refreshCookie = login.getCookie(REFRESH_COOKIE);
        String token = responseData(login).get("accessToken").stringValue();
        String refreshToken = refreshCookie.getValue();
        String sessionId = refreshToken.substring(0, refreshToken.indexOf('.'));
        when(refreshTokenRepository.findMemberId(sessionId)).thenReturn(Optional.of(MEMBER_ID));

        mockMvc.perform(delete(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(REFRESH_COOKIE, 0))
                .andExpect(cookie().path(REFRESH_COOKIE, "/api/member/refresh"));
        assertEquals(MemberState.WITHDRAWN, member.getState());
        assertNotNull(member.getDeletedAt());

        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(GlobalErrorCode.UNAUTHORIZED.getMessage()))
                .andExpect(jsonPath("$.data").doesNotExist());
        refresh(refreshCookie).andExpect(status().isUnauthorized());
        expectLoginFailure(PASSWORD);
    }

    @Test
    void requiresTheCurrentPasswordForProfileEditsAndWithdrawal() throws Exception {
        Member member = registerMember(PASSWORD);
        String token = accessToken();

        mockMvc.perform(patch(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"새 이름"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.errors[0].field").value("currentPassword"));
        mockMvc.perform(delete(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.errors[0].field").value("currentPassword"));
        assertEquals("Member", member.getName());
        assertEquals(MemberState.ACTIVE, member.getState());
    }

    @Test
    void rejectsProfileEditsAndWithdrawalWhenCurrentPasswordIsWrong() throws Exception {
        Member member = registerMember(PASSWORD);
        String token = accessToken();

        mockMvc.perform(patch(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"wrong-password!","name":"새 이름"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MemberErrorCode.CURRENT_PASSWORD_MISMATCH.getMessage()));
        mockMvc.perform(delete(PROFILE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"wrong-password!"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(MemberErrorCode.CURRENT_PASSWORD_MISMATCH.getMessage()));
        assertEquals("Member", member.getName());
        assertEquals(MemberState.ACTIVE, member.getState());
    }

    @Test
    void assignsDifferentIdsToTokensForTheSameMember() throws Exception {
        registerMember(PASSWORD);

        String firstId = jwtDecoder.decode(accessToken()).getId();
        String secondId = jwtDecoder.decode(accessToken()).getId();

        assertNotNull(firstId);
        assertNotNull(secondId);
        assertNotEquals(firstId, secondId);
    }

    @ParameterizedTest
    @EnumSource(MemberRole.class)
    void includesTheMembersRoleInTheAccessToken(MemberRole role) throws Exception {
        Member member = registerMember(PASSWORD);
        ReflectionTestUtils.setField(member, "role", role);

        assertEquals(role.name(), jwtDecoder.decode(accessToken()).getClaimAsString("role"));
    }

    @Test
    void refreshReturnsNewTokensAndUsesTheCurrentMemberRole() throws Exception {
        Member member = registerMember(PASSWORD);
        MockHttpServletResponse original = loginResponse();
        Cookie refreshCookie = original.getCookie(REFRESH_COOKIE);
        String refreshToken = refreshCookie.getValue();
        String sessionId = refreshToken.substring(0, refreshToken.indexOf('.'));
        when(refreshTokenRepository.findMemberId(sessionId)).thenReturn(Optional.of(MEMBER_ID));
        when(refreshTokenRepository.findTokenVersion(sessionId)).thenReturn(Optional.of(0L));
        when(refreshTokenRepository.rotate(eq(sessionId), eq(refreshToken), anyString(), eq(Duration.ofDays(7))))
                .thenReturn(true, false);
        ReflectionTestUtils.setField(member, "role", MemberRole.ADMIN);

        MockHttpServletResponse renewed = refresh(refreshCookie)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.data.expiresIn").value(1800))
                .andExpect(jsonPath("$.data.refreshToken").doesNotHaveJsonPath())
                .andExpect(cookie().httpOnly(REFRESH_COOKIE, true))
                .andExpect(cookie().maxAge(REFRESH_COOKIE, 604800))
                .andReturn().getResponse();
        assertNotEquals(refreshToken, renewed.getCookie(REFRESH_COOKIE).getValue());
        var newAccessToken = jwtDecoder.decode(responseData(renewed).get("accessToken").stringValue());
        assertEquals(MemberRole.ADMIN.name(), newAccessToken.getClaimAsString("role"));
        assertNotEquals(jwtDecoder.decode(responseData(original).get("accessToken").stringValue()).getId(), newAccessToken.getId());

        refresh(refreshCookie).andExpect(status().isUnauthorized());
    }

    @Test
    void roleChangeInvalidatesExistingAccessAndRefreshTokensWithReloginMessage() throws Exception {
        Member member = registerMember(PASSWORD);
        AtomicLong currentVersion = new AtomicLong();
        when(tokenVersions.get(MEMBER_ID)).thenAnswer(invocation -> currentVersion.get());
        when(tokenVersions.increment(MEMBER_ID)).thenAnswer(invocation -> currentVersion.incrementAndGet());

        MockHttpServletResponse login = loginResponse();
        Cookie refreshCookie = login.getCookie(REFRESH_COOKIE);
        String refreshToken = refreshCookie.getValue();
        String sessionId = refreshToken.substring(0, refreshToken.indexOf('.'));
        String accessToken = responseData(login).get("accessToken").stringValue();
        when(refreshTokenRepository.findMemberId(sessionId)).thenReturn(Optional.of(MEMBER_ID));
        when(refreshTokenRepository.findTokenVersion(sessionId)).thenReturn(Optional.of(0L));

        memberService.updateMember(MEMBER_ID, null, null, MemberRole.BRANCH_ADMIN, null);

        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GlobalErrorCode.TOKEN_VERSION_CHANGED.getMessage()));
        refresh(refreshCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GlobalErrorCode.TOKEN_VERSION_CHANGED.getMessage()));
        verify(refreshTokenRepository).revoke(sessionId, refreshToken);
    }

    @Test
    void rejectsRefreshForASuspendedMember() throws Exception {
        Member member = registerMember(PASSWORD);
        Cookie refreshCookie = loginResponse().getCookie(REFRESH_COOKIE);
        String refreshToken = refreshCookie.getValue();
        String sessionId = refreshToken.substring(0, refreshToken.indexOf('.'));
        when(refreshTokenRepository.findMemberId(sessionId)).thenReturn(Optional.of(MEMBER_ID));
        when(refreshTokenRepository.findTokenVersion(sessionId)).thenReturn(Optional.of(0L));
        ReflectionTestUtils.setField(member, "state", MemberState.SUSPENDED);

        refresh(refreshCookie).andExpect(status().isUnauthorized());
    }

    @Test
    void requiresTheCsrfHeaderEvenWhenARefreshCookieIsPresent() throws Exception {
        registerMember(PASSWORD);
        Cookie refreshCookie = loginResponse().getCookie(REFRESH_COOKIE);

        mockMvc.perform(post("/api/member/refresh").cookie(refreshCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    void requiresARefreshCookieEvenWithTheCsrfHeader() throws Exception {
        mockMvc.perform(post("/api/member/refresh").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutClearsTheCookieAndStopsThePresentedAccessToken() throws Exception {
        registerMember(PASSWORD);
        MockHttpServletResponse login = loginResponse();
        Cookie refreshCookie = login.getCookie(REFRESH_COOKIE);
        String refreshToken = refreshCookie.getValue();
        String sessionId = refreshToken.substring(0, refreshToken.indexOf('.'));
        String accessToken = responseData(login).get("accessToken").stringValue();
        String tokenId = jwtDecoder.decode(accessToken).getId();

        mockMvc.perform(delete("/api/member/refresh").cookie(refreshCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/member/refresh")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .cookie(refreshCookie))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value(REFRESH_COOKIE, ""))
                .andExpect(cookie().path(REFRESH_COOKIE, "/api/member/refresh"))
                .andExpect(cookie().maxAge(REFRESH_COOKIE, 0))
                .andExpect(cookie().httpOnly(REFRESH_COOKIE, true))
                .andExpect(cookie().secure(REFRESH_COOKIE, true))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")));
        verify(accessTokenDenylist).revoke(argThat(token -> tokenId.equals(token.getId())));
        verify(refreshTokenRepository).revoke(sessionId, refreshToken);

        when(accessTokenDenylist.isRevoked(tokenId)).thenReturn(true);
        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheRefreshSessionWhenTheAccessTokenHasExpired() throws Exception {
        registerMember(PASSWORD);
        Cookie refreshCookie = loginResponse().getCookie(REFRESH_COOKIE);
        String token = refreshCookie.getValue();
        String sessionId = token.substring(0, token.indexOf('.'));
        String expired = encode(jwtEncoder, Instant.now().minusSeconds(5));

        mockMvc.perform(delete("/api/member/refresh")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)
                        .cookie(refreshCookie))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(REFRESH_COOKIE, 0));
        verify(refreshTokenRepository).revoke(sessionId, token);
    }

    @Test
    void requiresATokenForProfileLookup() throws Exception {
        mockMvc.perform(get(PROFILE_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(GlobalErrorCode.UNAUTHORIZED.getMessage()))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void rejectsExpiredTokensAndTokensSignedByAnotherKey() throws Exception {
        registerMember(PASSWORD);

        String expired = encode(jwtEncoder, Instant.now().minusSeconds(5));
        JwtEncoder otherEncoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(new byte[32], "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256)
                .build();
        String wrongSignature = encode(otherEncoder, Instant.now().plusSeconds(900));

        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongSignature))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsPreviouslyIssuedTokenAfterMemberIsSuspended() throws Exception {
        Member member = registerMember(PASSWORD);
        String token = accessToken();
        ReflectionTestUtils.setField(member, "state", MemberState.SUSPENDED);

        mockMvc.perform(get(PROFILE_URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsTheSameErrorForUnknownEmailWrongPasswordAndInactiveMembers() throws Exception {
        expectLoginFailure(PASSWORD);

        Member member = registerMember(PASSWORD);
        expectLoginFailure("wrong-password!");

        ReflectionTestUtils.setField(member, "state", MemberState.SUSPENDED);
        expectLoginFailure(PASSWORD);

        ReflectionTestUtils.setField(member, "state", MemberState.WITHDRAWN);
        expectLoginFailure(PASSWORD);
    }

    @Test
    void rejectsPasswordPastTheBcryptByteLimit() throws Exception {
        String password = "가".repeat(23) + "!!?";
        registerMember(password);

        login(password).andExpect(status().isOk());
        expectLoginFailure(password + "가");
    }

    @Test
    void reportsInvalidEmailAndBlankPasswordInTheSameResponse() throws Exception {
        mockMvc.perform(post("/api/member/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"invalid-email","password":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(GlobalErrorCode.VALIDATION_FAILED.getMessage()))
                .andExpect(jsonPath("$.data.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.data.errors.length()").value(2))
                .andExpect(jsonPath("$.data.errors[?(@.field == 'email')].code").value(contains("Email")))
                .andExpect(jsonPath("$.data.errors[?(@.field == 'password')].code").value(contains("NotBlank")))
                .andExpect(jsonPath("$.data.errors[*].rejectedValue").doesNotExist());
    }

    private Member registerMember(String password) {
        Member member = new Member(EMAIL, "Member", passwordEncoder.encode(password), null);
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(member));
        when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
        when(memberRepository.findByIdForUpdate(MEMBER_ID)).thenReturn(Optional.of(member));
        when(memberRepository.existsByIdAndState(MEMBER_ID, MemberState.ACTIVE))
                .thenAnswer(invocation -> member.getState() == MemberState.ACTIVE);
        return member;
    }

    private String accessToken() throws Exception {
        return responseData(loginResponse()).get("accessToken").stringValue();
    }

    private MockHttpServletResponse loginResponse() throws Exception {
        return login(PASSWORD)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(1800))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotHaveJsonPath())
                .andExpect(cookie().httpOnly(REFRESH_COOKIE, true))
                .andExpect(cookie().secure(REFRESH_COOKIE, true))
                .andExpect(cookie().path(REFRESH_COOKIE, "/api/member/refresh"))
                .andExpect(cookie().maxAge(REFRESH_COOKIE, 604800))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
                .andReturn().getResponse();
    }

    private JsonNode responseData(MockHttpServletResponse response) throws Exception {
        return jsonMapper.readTree(response.getContentAsString()).get("data");
    }

    private ResultActions refresh(Cookie refreshCookie) throws Exception {
        return mockMvc.perform(post("/api/member/refresh")
                .header("X-Requested-With", "XMLHttpRequest")
                .cookie(refreshCookie));
    }

    private String encode(JwtEncoder encoder, Instant expiration) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("roomit")
                .subject(Long.toString(MEMBER_ID))
                .issuedAt(expiration.minusSeconds(900))
                .expiresAt(expiration)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(), claims))
                .getTokenValue();
    }

    private void expectLoginFailure(String password) throws Exception {
        login(password)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(MemberErrorCode.LOGIN_FAILED.getMessage()))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/api/member/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(EMAIL, password)));
    }
}
