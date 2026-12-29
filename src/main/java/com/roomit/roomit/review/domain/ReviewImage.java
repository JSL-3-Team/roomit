package com.roomit.roomit.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Entity
@Table(name = "review_image")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "image_id")
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    // 저장소 안의 파일 위치 (예: reviews/3/랜덤이름.jpg)
    @Column(name = "image_url", nullable = false, length = 500)
    private String location;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public ReviewImage(Long reviewId, String location, int sortOrder) {
        this.reviewId = reviewId;
        this.location = location;
        this.sortOrder = sortOrder;
        this.createdAt = OffsetDateTime.now();
    }

    // 리뷰별 저장 폴더
    public static String storageDirectory(Long reviewId) {
        return "reviews/" + reviewId;
    }

    // 화면에서 사진을 불러올 주소
    public String url() {
        return "/api/reviews/" + reviewId + "/images/" + id;
    }
}