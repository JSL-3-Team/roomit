package com.roomit.roomit.space.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Entity
@Table(name = "space_image")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpaceImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "image_id")
    private Long id;

    @Column(name = "space_id", nullable = false)
    private Long spaceId;

    // 이미지 저장소(RustFS, S3)에 저장된 파일의 위치
    @Column(name = "image_url", nullable = false, length = 500)
    private String location;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public SpaceImage(Long spaceId, String location, int sortOrder) {
        this.spaceId = spaceId;
        this.location = location;
        this.sortOrder = sortOrder;
        this.createdAt = OffsetDateTime.now();
    }

    // 화면에서 사진을 불러올 주소
    public String url() {
        return "/api/spaces/" + spaceId + "/images/" + id;
    }
}
