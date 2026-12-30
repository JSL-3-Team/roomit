package com.roomit.roomit.member.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.EmailVerificationRepository;
import com.roomit.roomit.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final EmailVerificationRepository verificationRepository;
    private final MemberRepository memberRepository;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.host:}")
    private String smtpHost;

    @Value("${app.email.from:}")
    private String from;

    public void send(String email) {
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(MemberErrorCode.EMAIL_ALREADY_EXISTS);
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || !StringUtils.hasText(smtpHost) || !StringUtils.hasText(from)) {
            throw new BusinessException(MemberErrorCode.EMAIL_SEND_FAILED);
        }

        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        try {
            if (!verificationRepository.issue(email, code)) {
                throw new BusinessException(MemberErrorCode.EMAIL_SEND_LIMIT);
            }
        } catch (DataAccessException exception) {
            throw new BusinessException(MemberErrorCode.EMAIL_VERIFICATION_UNAVAILABLE);
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("[Roomit] 회원가입 이메일 인증번호");
        message.setText("인증번호는 " + code + " 입니다.\n3분 안에 입력해 주세요.\n본인이 요청하지 않았다면 무시해 주세요.");
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            try {
                verificationRepository.deleteFailedCode(email, code);
            } catch (DataAccessException cleanupException) {
                log.warn("메일 발송 실패 후 인증번호 정리에 실패했습니다. TTL로 만료됩니다.");
            }
            // SMTP 예외에는 수신자 주소 등 개인정보가 포함될 수 있으므로 원문을 기록하지 않는다.
            log.warn("이메일 인증 메일 발송 실패: {}", exception.getClass().getSimpleName());
            throw new BusinessException(MemberErrorCode.EMAIL_SEND_FAILED);
        }
    }

    public void sendTemporaryPassword(String email, String temporaryPassword) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || !StringUtils.hasText(smtpHost) || !StringUtils.hasText(from)) {
            throw new BusinessException(MemberErrorCode.PASSWORD_RESET_EMAIL_FAILED);
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("[Roomit] 임시 비밀번호 안내");
        message.setText("요청하신 임시 비밀번호입니다.\n\n"
                + temporaryPassword
                + "\n\n로그인 후 내 정보에서 비밀번호를 변경해 주세요.\n"
                + "본인이 요청하지 않았다면 이 메일을 무시해 주세요.");
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            // SMTP 예외에는 수신자 주소 등 개인정보가 포함될 수 있으므로 원문을 기록하지 않는다.
            log.warn("임시 비밀번호 메일 발송 실패: {}", exception.getClass().getSimpleName());
            throw new BusinessException(MemberErrorCode.PASSWORD_RESET_EMAIL_FAILED);
        }
    }

    public String verify(String email, String code) {
        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        long result;
        try {
            result = verificationRepository.verify(email, code, token);
        } catch (DataAccessException exception) {
            throw new BusinessException(MemberErrorCode.EMAIL_VERIFICATION_UNAVAILABLE);
        }
        if (result == 0) {
            throw new BusinessException(MemberErrorCode.EMAIL_CODE_EXPIRED);
        }
        if (result == -1) {
            throw new BusinessException(MemberErrorCode.EMAIL_CODE_MISMATCH);
        }
        if (result == -2) {
            throw new BusinessException(MemberErrorCode.EMAIL_ATTEMPTS_EXCEEDED);
        }
        if (result != 1) {
            throw new BusinessException(MemberErrorCode.EMAIL_VERIFICATION_UNAVAILABLE);
        }
        return token;
    }

    public void requireVerified(String email, String token) {
        try {
            if (!verificationRepository.isVerified(email, token)) {
                throw new BusinessException(MemberErrorCode.EMAIL_NOT_VERIFIED);
            }
        } catch (DataAccessException exception) {
            throw new BusinessException(MemberErrorCode.EMAIL_VERIFICATION_UNAVAILABLE);
        }
    }

    public void deleteAfterSignupCommit(String email, String token) {
        // 회원 저장이 롤백되면 인증 상태를 유지하여 재시도할 수 있게 한다.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    verificationRepository.deleteVerification(email, token);
                } catch (DataAccessException exception) {
                    // 가입은 이미 완료됐다. 남은 상태는 TTL로 만료되며 이메일 UNIQUE가 재가입을 막는다.
                    log.warn("회원가입 후 이메일 인증 정보 정리에 실패했습니다. TTL로 만료됩니다.");
                }
            }
        });
    }
}
