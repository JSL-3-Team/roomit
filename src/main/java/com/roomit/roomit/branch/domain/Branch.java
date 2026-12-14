package com.roomit.roomit.branch.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "branch")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "branch_id")
    private Long id;

    @Column(name = "branch_name", nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 300)
    private String address;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "google_place_id", unique = true, length = 300)
    private String googlePlaceId;

    @Column(name = "reservation_url", length = 500)
    private String reservationUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StoreStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    public static Branch create(
            String name,
            String address,
            String phoneNumber,
            BigDecimal latitude,
            BigDecimal longitude,
            String googlePlaceId,
            String reservationUrl
    ) {
        Branch branch = new Branch();
        branch.name = name;
        branch.address = address;
        branch.phoneNumber = phoneNumber;
        branch.latitude = latitude;
        branch.longitude = longitude;
        branch.googlePlaceId = googlePlaceId;
        branch.reservationUrl = reservationUrl;
        branch.status = StoreStatus.OPEN;
        branch.createdAt = OffsetDateTime.now();
        return branch;
    }
}