package com.roomit.roomit.global.config;

import com.roomit.roomit.global.exception.GlobalErrorCode;
import com.roomit.roomit.global.response.ApiResponse;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    static RoleHierarchy roleHierarchy() {
        // 상위 역할은 하위 역할의 API에도 접근할 수 있다.
        return RoleHierarchyImpl.withDefaultRolePrefix()
                .role("ADMIN").implies("BRANCH_ADMIN")
                .role("BRANCH_ADMIN").implies("USER")
                .build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper) throws Exception {
        var paths = PathPatternRequestMatcher.withDefaults();
        // 전체 관리자 API는 /api/admin/** 아래에 둔다. ADMIN만 접근할 수 있다.
        var admin = paths.matcher("/api/admin/**");
        // 지점 관리자 API는 /api/branch-admin/** 아래에 둔다. BRANCH_ADMIN과 ADMIN이 접근할 수 있다.
        var branchAdmin = paths.matcher("/api/branch-admin/**");
        // 일반 회원 API는 /api/user/** 아래에 둔다. 역할 계층에 따라 세 역할 모두 접근할 수 있다.
        var user = paths.matcher("/api/user/**");
        // 기존 접두사 밖에 보호할 API를 추가하면 권한 규칙과 이 목록에 모두 등록해야 JWT를 읽는다.
        var protectedPaths = new OrRequestMatcher(admin, branchAdmin, user);
        DefaultBearerTokenResolver bearerTokens = new DefaultBearerTokenResolver();
        AuthenticationEntryPoint authenticationEntryPoint = (request, response, exception) ->
                writeSecurityError(response, jsonMapper, GlobalErrorCode.UNAUTHORIZED);
        AccessDeniedHandler accessDeniedHandler = (request, response, exception) ->
                writeSecurityError(response, jsonMapper, GlobalErrorCode.FORBIDDEN);
        return http
                // Authorization 헤더로 JWT를 전달하는 방식을 전제로 한다.
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(admin).hasRole("ADMIN")
                        .requestMatchers(branchAdmin).hasRole("BRANCH_ADMIN")
                        .requestMatchers(user).hasRole("USER")
                        // 등록된 규칙에 해당하지 않는 요청은 공개한다.
                        .anyRequest().permitAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(request -> protectedPaths.matches(request) ? bearerTokens.resolve(request) : null)
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .build();
    }

    private static void writeSecurityError(
            HttpServletResponse response, JsonMapper jsonMapper, GlobalErrorCode errorCode) throws java.io.IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(java.nio.charset.StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getOutputStream(),
                new ApiResponse<>(errorCode.getStatus(), errorCode.getMessage(), null));
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        // JWT의 role을 hasRole()이 확인하는 ROLE_* 권한으로 변환한다.
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
