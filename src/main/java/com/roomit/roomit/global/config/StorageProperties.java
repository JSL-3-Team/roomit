package com.roomit.roomit.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

// application.yaml의 storage: 묶음을 한 번에 받아 오는 객체
@ConfigurationProperties(prefix = "storage")
public record StorageProperties(
        String endpoint,   // 접속 주소 (개발: RustFS, 배포: S3)
        String region,     // 지역 (ap-northeast-2 = 서울)
        String bucket,     // 버킷 이름
        String accessKey,  // 접속 아이디   (yaml: access-key)
        String secretKey   // 접속 비밀번호 (yaml: secret-key)
) {
}
