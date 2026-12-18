package com.roomit.roomit.member.service;

import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberService memberService;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesProfileChangesAndRejectsAllAccessTokensAfterWithdrawal() {
        Member member = memberRepository.saveAndFlush(new Member(
                UUID.randomUUID() + "@example.com", "Member", "unused-password-hash", "010-1111-2222"));
        long memberId = member.getId();
        String token = jwtTokenService.issueAccessToken(memberId, member.getRole().name()).getTokenValue();
        jwtDecoder.decode(token);

        memberService.updateProfile(memberId, "새 이름", null);
        entityManager.flush();
        entityManager.clear();

        Member updated = memberRepository.findById(memberId).orElseThrow();
        assertEquals("새 이름", updated.getName());
        assertEquals("010-1111-2222", updated.getPhoneNumber());

        memberService.withdraw(memberId);
        entityManager.flush();
        entityManager.clear();

        Member withdrawn = memberRepository.findById(memberId).orElseThrow();
        assertEquals(MemberState.WITHDRAWN, withdrawn.getState());
        assertNotNull(withdrawn.getDeletedAt());
        assertThrows(BadJwtException.class, () -> jwtDecoder.decode(token));
    }
}
