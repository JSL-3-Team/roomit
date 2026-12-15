package com.roomit.roomit.branch.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalTime;
import java.time.OffsetDateTime;

@Entity
@Table(name = "branch_operating_hour", uniqueConstraints =
        @UniqueConstraint(name = "uk_branch_operating_hour_branch_day", columnNames = {"branch_id", "day_of_week"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BranchOperatingHour {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "operating_hour_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    // 월요일은 1, 일요일은 7로 저장
    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public static BranchOperatingHour create(Branch branch, short dayOfWeek,
                                               LocalTime openTime, LocalTime closeTime, boolean closed) {
        BranchOperatingHour operatingHour = new BranchOperatingHour();
        operatingHour.branch = branch;
        operatingHour.dayOfWeek = dayOfWeek;
        operatingHour.updateHours(openTime, closeTime, closed);
        return operatingHour;
    }

    public void updateHours(LocalTime openTime, LocalTime closeTime, boolean closed) {
        this.closed = closed;
        this.openTime = closed ? null : openTime;
        this.closeTime = closed ? null : closeTime;
    }
}