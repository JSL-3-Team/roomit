package com.roomit.roomit.branch.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "branch_holiday", uniqueConstraints =
        @UniqueConstraint(name = "branch_holiday_branch_id_holiday_date_key", columnNames = {"branch_id", "holiday_date"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BranchHoliday {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "holiday_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Column(length = 255)
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public static BranchHoliday create(Branch branch, LocalDate holidayDate, String reason) {
        BranchHoliday holiday = new BranchHoliday();
        holiday.branch = branch;
        holiday.holidayDate = holidayDate;
        holiday.reason = reason == null || reason.isBlank() ? null : reason.trim();
        return holiday;
    }
}
