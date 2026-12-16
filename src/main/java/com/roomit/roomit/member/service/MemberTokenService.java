package com.roomit.roomit.member.service;

import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.exception.MemberErrorCode;
import com.roomit.roomit.member.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberTokenService {

    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);
    private static final Pattern REFRESH_TOKEN_FORMAT = Pattern.compile("[0-9a-f]{32}\\.[A-Za-z0-9_-]{43}");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtTokenService jwtTokenService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberService memberService;

    public Tokens issue(Member member) {
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        Jwt accessToken = jwtTokenService.issueAccessToken(member.getId(), member.getRole().name());
        String refreshToken = newRefreshToken(sessionId);
        try {
            refreshTokenRepository.issue(sessionId, member.getId(), refreshToken, REFRESH_TOKEN_LIFETIME);
            return new Tokens(accessToken, refreshToken, REFRESH_TOKEN_LIFETIME);
        } catch (DataAccessException exception) {
            log.warn("리프레시 토큰 저장에 실패했습니다.", exception);
            throw new BusinessException(MemberErrorCode.REFRESH_TOKEN_UNAVAILABLE);
        }
    }

    public Tokens refresh(String refreshToken) {
        if (refreshToken == null || !REFRESH_TOKEN_FORMAT.matcher(refreshToken).matches()) {
            throw new BusinessException(MemberErrorCode.INVALID_REFRESH_TOKEN);
        }
        String sessionId = refreshToken.substring(0, refreshToken.indexOf('.'));
        try {
            long memberId = refreshTokenRepository.findMemberId(sessionId)
                    .orElseThrow(() -> new BusinessException(MemberErrorCode.INVALID_REFRESH_TOKEN));
            Member member = memberService.getActiveMember(memberId);
            Jwt accessToken = jwtTokenService.issueAccessToken(memberId, member.getRole().name());
            String nextToken = newRefreshToken(sessionId);
            if (!refreshTokenRepository.rotate(sessionId, refreshToken, nextToken, REFRESH_TOKEN_LIFETIME)) {
                throw new BusinessException(MemberErrorCode.INVALID_REFRESH_TOKEN);
            }
            return new Tokens(accessToken, nextToken, REFRESH_TOKEN_LIFETIME);
        } catch (DataAccessException exception) {
            log.warn("토큰 갱신에 필요한 데이터를 처리할 수 없습니다.", exception);
            throw new BusinessException(MemberErrorCode.REFRESH_TOKEN_UNAVAILABLE);
        }
    }

    private static String newRefreshToken(String sessionId) {
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        return sessionId + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }

    public record Tokens(Jwt accessToken, String refreshToken, Duration refreshLifetime) {
        @Override
        public String toString() {
            return "Tokens[redacted]";
        }
    }
}
