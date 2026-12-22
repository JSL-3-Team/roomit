package com.roomit.roomit.branch.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Entity
@Table(name = "branch_image")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BranchImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "image_id")
    private Long id;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "image_url", nullable = false, length = 500)
    private String location;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public BranchImage(Long branchId, String location, int sortOrder) {
        this.branchId = branchId;
        this.location = location;
        this.sortOrder = sortOrder;
        this.createdAt = OffsetDateTime.now();
    }

    public static String storageDirectory(Long branchId) {
        return "branches/" + branchId;
    }

    public boolean isStoredObject() {
        return location.startsWith(storageDirectory(branchId) + "/");
    }

    public String url() {
        return isStoredObject() ? "/api/branches/" + branchId + "/images/" + id : location;
    }
}
