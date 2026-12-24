package com.roomit.roomit.space.domain;

import com.roomit.roomit.branch.domain.Branch;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Entity
@Table(name = "space")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Space {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "space_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @Column(name = "space_name", nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "price_hour", nullable = false)
    private long priceHour;

    @Enumerated(EnumType.STRING)
    @Column(name = "space_status", nullable = false, length = 20)
    private SpaceStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    public static Space create(Branch branch, String name, int capacity, long priceHour) {
        Space space = new Space();
        space.branch = branch;
        space.name = name;
        space.capacity = capacity;
        space.priceHour = priceHour;
        space.status = SpaceStatus.AVAILABLE;
        return space;
    }

    // 공간의 이름, 수용 인원, 시간당 가격, 이용 상태를 한 번에 수정
    public void update(String name, int capacity, long priceHour, SpaceStatus status) {
        this.name = name;
        this.capacity = capacity;
        this.priceHour = priceHour;
        this.status = status;
    }

    public void delete() {
        // 삭제 시각 기록
        this.deletedAt = OffsetDateTime.now();
    }
}