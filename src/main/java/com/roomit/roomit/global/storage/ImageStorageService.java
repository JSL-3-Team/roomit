package com.roomit.roomit.global.storage;

import com.roomit.roomit.global.config.StorageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

// 이미지 저장소(개발: RustFS, 배포: S3)에 사진을 올리는 공용 서비스
@Service
@RequiredArgsConstructor
public class ImageStorageService {

    private final S3Client s3Client;
    private final StorageProperties storage;

    // 사진을 저장소에 올리고, DB에 저장할 키를 돌려준다
    // 예: upload(사진, "branches/3") → "branches/3/UUID.jpg"
    public String upload(MultipartFile file, String directory) {
        // 1 겹치지 않는 키 만들기
        String key = directory + "/" + UUID.randomUUID() + getExtension(file.getOriginalFilename());

        // 2 저장소에 올리기
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(storage.bucket())
                .key(key)
                .contentType(file.getContentType())
                .build();
        try {
            s3Client.putObject(request, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 파일을 읽지 못했습니다.", e);
        }

        // 3 키 돌려주기
        return key;
    }

    // a.jpg → .jpg (확장자가 없으면 빈 문자열)
    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf("."));
    }
}
