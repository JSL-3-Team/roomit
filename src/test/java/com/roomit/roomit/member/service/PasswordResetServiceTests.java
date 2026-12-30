package com.roomit.roomit.member.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.security.MemberTokenVersionRepository;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.member.repository.PasswordResetRateLimitRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTests {

    private static final String EMAIL = "member@example.com";
    private static final String NAME = "Roomit Member";

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailVerificationService emailService;

    @Mock
    private PasswordResetRateLimitRepository rateLimitRepository;

    @Mock
    private MemberTokenVersionRepository tokenVersions;

    @InjectMocks
    private PasswordResetService passwordResetService;

    @Test
    void emailsTemporaryPasswordAndChangesPasswordWhenEmailAndNameMatch() {
        Member member = new Member(EMAIL, NAME, "old-hash", null);
        ReflectionTestUtils.setField(member, "id", 42L);
        when(rateLimitRepository.reserve(EMAIL)).thenReturn(true);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(member));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-temporary-password");

        passwordResetService.reset(EMAIL, NAME);

        assertEquals("encoded-temporary-password", member.getPassword());
        ArgumentCaptor<String> temporaryPassword = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendTemporaryPassword(org.mockito.ArgumentMatchers.eq(EMAIL), temporaryPassword.capture());
        assertTrue(temporaryPassword.getValue().startsWith("!"));
        assertEquals(33, temporaryPassword.getValue().length());
        verify(tokenVersions).increment(member.getId());
    }

    @Test
    void doesNotRevealWhetherEmailOrNameMatches() {
        Member member = new Member(EMAIL, NAME, "old-hash", null);
        ReflectionTestUtils.setField(member, "id", 42L);
        when(rateLimitRepository.reserve(EMAIL)).thenReturn(true);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(member));

        passwordResetService.reset(EMAIL, "Different name");

        assertEquals("old-hash", member.getPassword());
        verify(emailService, never()).sendTemporaryPassword(anyString(), anyString());
        verify(tokenVersions, never()).increment(member.getId());
    }

    @Test
    void rejectsRequestsOverTheRedisRateLimit() {
        when(rateLimitRepository.reserve(EMAIL)).thenReturn(false);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> passwordResetService.reset(EMAIL, NAME));

        assertEquals(MemberErrorCode.PASSWORD_RESET_LIMIT, exception.getErrorCode());
        verify(memberRepository, never()).findByEmail(anyString());
    }
}
