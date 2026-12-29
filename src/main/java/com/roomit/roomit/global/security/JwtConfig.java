package com.roomit.roomit.global.security;

import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.repository.MemberRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    static final String ISSUER = "roomit";
    private static final String KEY_ERROR = "JWT_SECRET must be a Base64-encoded key of at least 32 bytes";

    @Bean
    SecretKey jwtSigningKey(@Value("${app.jwt.secret}") String secret) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(KEY_ERROR);
        }
        if (key.length < 32) {
            throw new IllegalStateException(KEY_ERROR);
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSigningKey).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey, AccessTokenDenylist denylist,
                          MemberTokenVersionRepository tokenVersions, MemberRepository memberRepository) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        var validators = new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(ISSUER),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, JwtConfig::isMemberId));
        decoder.setJwtValidator(jwt -> {
            OAuth2TokenValidatorResult result = validators.validate(jwt);
            if (result.hasErrors()) {
                return result;
            }
            if (denylist.isRevoked(jwt.getId())) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Access token revoked", null));
            }
            long memberId = Long.parseLong(jwt.getSubject());
            if (!memberRepository.existsByIdAndState(memberId, MemberState.ACTIVE)) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Member account inactive", null));
            }
            Object tokenVersionClaim = jwt.getClaims().get("tokenVersion");
            if (!(tokenVersionClaim instanceof Number tokenVersion)
                    || tokenVersion.longValue() != tokenVersions.get(memberId)) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("token_version_changed", "Member authorization changed; login again", null));
            }
            return result;
        });
        return decoder;
    }

    private static boolean isMemberId(String subject) {
        if (subject == null) {
            return false;
        }
        try {
            return Long.parseLong(subject) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }
}
