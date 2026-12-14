package com.roomit.roomit.member.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;

    @Transactional
    public Member signup(String email, String name, String password, String phoneNumber, String verificationToken) {
        if (password == null || password.isBlank() || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !password.matches("(?s).*\\p{Punct}.*")) {
            throw new BusinessException(MemberErrorCode.INVALID_PASSWORD);
        }
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(MemberErrorCode.EMAIL_ALREADY_EXISTS);
        }
        emailVerificationService.requireVerified(email, verificationToken);

        Member member = new Member(email, name, passwordEncoder.encode(password), phoneNumber);
        try {
            Member saved = memberRepository.saveAndFlush(member);
            emailVerificationService.deleteAfterSignupCommit(email, verificationToken);
            return saved;
        } catch (DataIntegrityViolationException exception) {
            // 동시 가입 요청으로 사전 중복 확인을 통과한 경우에도 DB 제약 조건으로 처리한다.
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException constraintException
                        && "uk_member_email".equals(constraintException.getConstraintName())) {
                    throw new BusinessException(MemberErrorCode.EMAIL_ALREADY_EXISTS);
                }
            }
            throw exception;
        }
    }
}
