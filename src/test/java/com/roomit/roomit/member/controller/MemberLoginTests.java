package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.exception.GlobalExceptionHandler;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.member.service.MemberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MemberLoginTests {

    private static final String EMAIL = "member@example.com";
    private static final String PASSWORD = "correct-password!";

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MemberService memberService = new MemberService(memberRepository, passwordEncoder, null);
        mockMvc = MockMvcBuilders.standaloneSetup(new MemberController(memberService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsMemberWithoutPassword() throws Exception {
        registerMember(PASSWORD);

        login(PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.password").doesNotExist());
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
    void rejectsBlankPassword() throws Exception {
        login(" ").andExpect(status().isBadRequest());
    }

    private Member registerMember(String password) {
        Member member = new Member(EMAIL, "Member", passwordEncoder.encode(password), null);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(member));
        return member;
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
