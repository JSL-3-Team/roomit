package com.roomit.roomit.member.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.security.MemberTokenVersionRepository;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.member.repository.PasswordResetRateLimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailService;
    private final PasswordResetRateLimitRepository rateLimitRepository;
    private final MemberTokenVersionRepository tokenVersions;

    @Transactional
    public void reset(String email, String name) {
        try {
            if (!rateLimitRepository.reserve(email)) {
                throw new BusinessException(MemberErrorCode.PASSWORD_RESET_LIMIT);
            }
        } catch (DataAccessException exception) {
            throw new BusinessException(MemberErrorCode.PASSWORD_RESET_UNAVAILABLE);
        }

        Optional<Member> candidate = memberRepository.findByEmail(email.strip());
        if (candidate.isEmpty()) {
            return;
        }

        Member member = candidate.get();
        if (member.getState() != MemberState.ACTIVE || !member.getName().equals(name.strip())) {
            return;
        }

        String temporaryPassword = temporaryPassword();
        String encodedPassword = passwordEncoder.encode(temporaryPassword);
        emailService.sendTemporaryPassword(email.strip(), temporaryPassword);
        member.changePassword(encodedPassword);
        tokenVersions.increment(member.getId());
    }

    private static String temporaryPassword() {
        byte[] randomBytes = new byte[24];
        RANDOM.nextBytes(randomBytes);
        return "!" + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }
}
