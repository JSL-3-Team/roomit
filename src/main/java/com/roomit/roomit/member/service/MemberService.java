package com.roomit.roomit.member.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.pagination.Pagination;
import com.roomit.roomit.global.security.MemberTokenVersionRepository;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.controller.dto.MemberSearchField;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private static final int MAX_PASSWORD_BYTES = 72;
    private static final Sort LATEST_SIGNUP_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;
    private final MemberTokenVersionRepository tokenVersions;

    public Member login(String email, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BusinessException(MemberErrorCode.LOGIN_FAILED);
        }

        Member member = memberRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.LOGIN_FAILED));
        if (!passwordEncoder.matches(password, member.getPassword()) || member.getState() != MemberState.ACTIVE) {
            throw new BusinessException(MemberErrorCode.LOGIN_FAILED);
        }
        return member;
    }

    public Member getActiveMember(long memberId) {
        return requireActive(memberRepository.findById(memberId));
    }

    public Page<Member> searchMembers(String keyword, MemberSearchField field, MemberState state, int page, int size) {
        Pageable pageable = Pagination.pageable(page, size, LATEST_SIGNUP_FIRST);
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        if (!hasKeyword) {
            return state == null ? memberRepository.findAll(pageable) : memberRepository.findByState(state, pageable);
        }
        String searchTerm = keyword.strip();
        if (field == null) {
            return state == null
                    ? memberRepository.findByNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrPhoneNumberContainingIgnoreCase(
                            searchTerm, searchTerm, searchTerm, pageable)
                    : memberRepository.searchByStateAndKeyword(state, searchTerm, pageable);
        }
        return searchByField(searchTerm, field, state, pageable);
    }

    private Page<Member> searchByField(String keyword, MemberSearchField field, MemberState state, Pageable pageable) {
        return switch (field) {
            case NAME -> state == null
                    ? memberRepository.findByNameContainingIgnoreCase(keyword, pageable)
                    : memberRepository.findByStateAndNameContainingIgnoreCase(state, keyword, pageable);
            case EMAIL -> state == null
                    ? memberRepository.findByEmailContainingIgnoreCase(keyword, pageable)
                    : memberRepository.findByStateAndEmailContainingIgnoreCase(state, keyword, pageable);
            case PHONE_NUMBER -> state == null
                    ? memberRepository.findByPhoneNumberContainingIgnoreCase(keyword, pageable)
                    : memberRepository.findByStateAndPhoneNumberContainingIgnoreCase(state, keyword, pageable);
        };
    }

    public Member getMemberById(long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
    }

    @Transactional
    public Member updateMember(long memberId, String name, String phoneNumber, MemberRole role, MemberState state) {
        Member member = memberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        boolean roleChanged = role != null && role != member.getRole();
        member.updateByAdmin(name, phoneNumber, role, state);
        if (roleChanged) {
            tokenVersions.increment(memberId);
        }
        return member;
    }

    @Transactional
    public void withdrawByAdmin(long memberId) {
        Member member = memberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        member.withdraw();
    }

    @Transactional
    public Member updateProfile(long memberId, String currentPassword, String name, String phoneNumber,
                                String newPassword) {
        Member member = requireActive(memberRepository.findByIdForUpdate(memberId));
        requireCurrentPassword(member, currentPassword);
        if (newPassword != null) {
            requireValidNewPassword(newPassword);
            if (newPassword.equals(currentPassword)) {
                throw new BusinessException(MemberErrorCode.NEW_PASSWORD_SAME_AS_CURRENT);
            }
            member.changePassword(passwordEncoder.encode(newPassword));
        }
        member.updateProfile(name, phoneNumber);
        return member;
    }

    @Transactional
    public void withdraw(long memberId, String currentPassword) {
        Member member = requireActive(memberRepository.findByIdForUpdate(memberId));
        requireCurrentPassword(member, currentPassword);
        member.withdraw();
    }

    private void requireCurrentPassword(Member member, String currentPassword) {
        if (currentPassword == null || currentPassword.isBlank()
                || currentPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES
                || !passwordEncoder.matches(currentPassword, member.getPassword())) {
            throw new BusinessException(MemberErrorCode.CURRENT_PASSWORD_MISMATCH);
        }
    }

    private static Member requireActive(Optional<Member> candidate) {
        return candidate
                .filter(member -> member.getState() == MemberState.ACTIVE)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.AUTHENTICATION_REQUIRED));
    }

    private static void requireValidNewPassword(String password) {
        if (password == null || password.isBlank() || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES
                || !password.matches("(?s).*\\p{Punct}.*")) {
            throw new BusinessException(MemberErrorCode.INVALID_PASSWORD);
        }
    }

    @Transactional
    public Member signup(String email, String name, String password, String phoneNumber, String verificationToken) {
        requireValidNewPassword(password);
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
