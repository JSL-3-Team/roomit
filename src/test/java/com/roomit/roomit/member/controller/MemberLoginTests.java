package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.config.PasswordConfig;
import com.roomit.roomit.global.config.SecurityConfig;
import com.roomit.roomit.global.exception.GlobalErrorCode;
import com.roomit.roomit.global.security.JwtConfig;
import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.member.service.EmailVerificationService;
import com.roomit.roomit.member.service.MemberService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Optional;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MemberController.class)
@Import({MemberService.class, PasswordConfig.class, SecurityConfig.class, JwtConfig.class, JwtTokenService.class})
class MemberLoginTests {

    private static final long MEMBER_ID = 42L;
    private static final String EMAIL = "member@example.com";
    private static final String PASSWORD = "correct-password!";

    @MockitoBean
    private MemberRepository memberRepository;

    @MockitoBean
    private EmailVerificationService emailVerificationService;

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

    @Test
    void returnsMemberAndAccessTokenAndAcceptsItForProfileLookup() throws Exception {
        registerMember(PASSWORD);

        String token = accessToken();
        mockMvc.perform(get("/api/member/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(MEMBER_ID))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist());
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
    void requiresATokenForProfileLookup() throws Exception {
        mockMvc.perform(get("/api/member/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")));
    }

    @Test
    void rejectsExpiredTokensAndTokensSignedByAnotherKey() throws Exception {
        registerMember(PASSWORD);

        String expired = encode(jwtEncoder, Instant.now().minusSeconds(5));
        JwtEncoder otherEncoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(new byte[32], "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256)
                .build();
        String wrongSignature = encode(otherEncoder, Instant.now().plusSeconds(900));

        mockMvc.perform(get("/api/member/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/member/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongSignature))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsPreviouslyIssuedTokenAfterMemberIsSuspended() throws Exception {
        Member member = registerMember(PASSWORD);
        String token = accessToken();
        ReflectionTestUtils.setField(member, "state", MemberState.SUSPENDED);

        mockMvc.perform(get("/api/member/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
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
        return member;
    }

    private String accessToken() throws Exception {
        String response = login(PASSWORD)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(1800))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(response).at("/data/accessToken").stringValue();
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
