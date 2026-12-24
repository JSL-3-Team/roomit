package com.roomit.roomit.global.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.InstanceProfileCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;

@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class S3Config {

    //
    // RustFS(배포 때는 S3)에 접속된 S3Client를 만들어 스프링에 맡겨 두기
    @Bean
    public S3Client s3Client(StorageProperties storage) {
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(storage.region()));

        if (storage.endpoint() != null
                && !storage.endpoint().isBlank()) {

            // 로컬 환경: RustFS
            builder.endpointOverride(URI.create(storage.endpoint()))
                    .credentialsProvider(
                            StaticCredentialsProvider.create(
                                    AwsBasicCredentials.create(
                                            storage.accessKey(),
                                            storage.secretKey()
                                    )
                            )
                    )
                    .forcePathStyle(true);
        } else {
            // 운영 환경: AWS S3 (EC2 IAM 역할 인증)
            builder.credentialsProvider(
                    InstanceProfileCredentialsProvider.create()
            );
        }

        return builder.build();
    }
}
