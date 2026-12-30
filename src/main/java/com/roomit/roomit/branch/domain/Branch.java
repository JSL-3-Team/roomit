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

    // 이 지점을 담당하는 BRANCH_ADMIN 회원 ID. 아직 담당자가 없으면 null.
    // 한 회원이 여러 지점을 담당할 수 있다.
    @Column(name = "branch_admin_member_id")
    private Long branchAdminMemberId;

    @Column(name = "branch_name", nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 300)
    private String address;

    // 층, 호수 같은 상세주소. 입력하지 않았으면 null
    @Column(name = "address_detail", length = 100)
    private String addressDetail;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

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
            BigDecimal longitude
    ) {
        Branch branch = new Branch();
        branch.name = name;
        branch.address = address;
        branch.phoneNumber = phoneNumber;
        branch.latitude = latitude;
        branch.longitude = longitude;
        branch.status = StoreStatus.OPEN;
        branch.createdAt = OffsetDateTime.now();
        return branch;
    }

    // 주소가 바뀌면 서비스에서 다시 조회한 좌표까지 함께 갱신
    public void update(String name, String address, String phoneNumber,
                       BigDecimal latitude, BigDecimal longitude) {
        this.name = name;
        this.address = address;
        this.phoneNumber = phoneNumber;
        this.latitude = latitude;
        this.longitude = longitude;
        this.updatedAt = OffsetDateTime.now();
    }

    // 상세주소만 변경. 빈 값이면 상세주소 삭제
    public void changeAddressDetail(String addressDetail) {
        this.addressDetail = addressDetail == null || addressDetail.isBlank() ? null : addressDetail.trim();
        this.updatedAt = OffsetDateTime.now();
    }

    // 전화번호만 변경. 빈 값이면 전화번호 삭제
    public void changePhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber.trim();
        this.updatedAt = OffsetDateTime.now();
    }

    // 지점 관리자가 등록한 지점은 ADMIN이 승인할 때까지 승인 대기 상태로 둔다.
    public void waitForApproval() {
        this.status = StoreStatus.PENDING;
    }

    // 운영 상태 변경 시 수정 시각도 함께 기록
    public void changeStatus(StoreStatus status) {
        this.status = status;
        this.updatedAt = OffsetDateTime.now();
    }

    // 관리자 계정을 배정하거나 null로 해제한다. 역할과 활성 상태 검증은 서비스에서 수행한다.
    public void assignBranchAdmin(Long memberId) {
        this.branchAdminMemberId = memberId;
        this.updatedAt = OffsetDateTime.now();
    }

    // 실제 행은 지우지 않고 삭제 시각을 기록해 검색에서 제외
    public void delete() {
        // 담당자 연결을 해제해, 그 회원을 다른 지점에 지정할 수 있게 한다. 회원 계정과 권한은 그대로 둔다.
        this.branchAdminMemberId = null;
        this.deletedAt = OffsetDateTime.now();
        this.updatedAt = this.deletedAt;
    }

    public boolean isManagedBy(Long memberId) {
        return branchAdminMemberId != null && branchAdminMemberId.equals(memberId);
    }
}
