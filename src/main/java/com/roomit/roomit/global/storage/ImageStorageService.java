package com.roomit.roomit.global.storage;

import com.roomit.roomit.global.config.StorageProperties;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.exception.GlobalErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.io.IOException;
import java.io.UncheckedIOException;

// 이미지 저장소(개발: RustFS, 배포: S3)에 사진을 올리는 공용 서비스
@Service
@RequiredArgsConstructor
@Slf4j
public class ImageStorageService {

    private final S3Client s3Client;
    private final StorageProperties storage;

    public void upload(MultipartFile file, String key, String contentType) {
        if (ImageFormat.detect(file).isEmpty()) {
            throw new BusinessException(GlobalErrorCode.INVALID_IMAGE_FILE);
        }
        try (var input = file.getInputStream()) {
            s3Client.putObject(request -> request.bucket(storage.bucket()).key(key).contentType(contentType),
                    RequestBody.fromInputStream(input, file.getSize()));
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 파일을 읽지 못했습니다.", e);
        }
    }

    public ResponseInputStream<GetObjectResponse> download(String key) {
        return s3Client.getObject(request -> request.bucket(storage.bucket()).key(key));
    }

    public void deleteAfterRollback(String key) {
        try {
            s3Client.deleteObject(request -> request.bucket(storage.bucket()).key(key));
        } catch (SdkException e) {
            log.warn("롤백된 사진을 저장소에서 삭제하지 못했습니다. key={}", key, e);
        }
    }
}
