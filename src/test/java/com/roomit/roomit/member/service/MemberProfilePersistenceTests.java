package com.roomit.roomit.member.service;

import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class MemberProfilePersistenceTests {

    private static final String PASSWORD = "correct-password!";

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberService memberService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesProfileChangesAndRejectsAllAccessTokensAfterWithdrawal() {
        Member member = memberRepository.saveAndFlush(new Member(
                UUID.randomUUID() + "@example.com", "Member", passwordEncoder.encode(PASSWORD), "010-1111-2222"));
        long memberId = member.getId();
        String token = jwtTokenService.issueAccessToken(memberId, member.getRole().name(), 0L).getTokenValue();
        jwtDecoder.decode(token);

        memberService.updateProfile(memberId, PASSWORD, "새 이름", null, null);
        entityManager.flush();
        entityManager.clear();

        Member updated = memberRepository.findById(memberId).orElseThrow();
        assertEquals("새 이름", updated.getName());
        assertEquals("010-1111-2222", updated.getPhoneNumber());
        jwtDecoder.decode(token);

        memberService.withdraw(memberId, PASSWORD);
        entityManager.flush();
        entityManager.clear();

        Member withdrawn = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberState.WITHDRAWN, withdrawn.getState());
        assertNotNull(withdrawn.getDeletedAt());
        assertThrows(BadJwtException.class, () -> jwtDecoder.decode(token));
    }

    @Test
    void savesTheNewPassword() {
        String newPassword = "different-password!";
        Member member = memberRepository.saveAndFlush(new Member(
                UUID.randomUUID() + "@example.com", "Member", passwordEncoder.encode(PASSWORD), null));
        long memberId = member.getId();
        memberService.updateProfile(memberId, PASSWORD, null, null, newPassword);
        entityManager.flush();
        entityManager.clear();

        Member updated = memberService.login(member.getEmail(), newPassword);
        assertEquals(memberId, updated.getId());
    }
}
