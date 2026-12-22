package com.roomit.roomit.global.storage;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HexFormat;
import java.util.Optional;

public enum ImageFormat {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    GIF("gif", "image/gif"),
    WEBP("webp", "image/webp");

    private final String extension;
    private final String contentType;

    ImageFormat(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String extension() {
        return extension;
    }

    public String contentType() {
        return contentType;
    }

    public static Optional<ImageFormat> detect(MultipartFile file) {
        try (var input = file.getInputStream()) {
            String header = HexFormat.of().formatHex(input.readNBytes(12));
            if (header.startsWith("ffd8ff")) return Optional.of(JPEG);
            if (header.startsWith("89504e470d0a1a0a")) return Optional.of(PNG);
            if (header.startsWith("474946383761") || header.startsWith("474946383961")) return Optional.of(GIF);
            if (header.length() == 24 && header.startsWith("52494646")
                    && header.endsWith("57454250")) return Optional.of(WEBP);
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 형식을 확인하지 못했습니다.", e);
        }
    }
}
