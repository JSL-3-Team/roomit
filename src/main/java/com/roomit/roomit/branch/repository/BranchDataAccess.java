package com.roomit.roomit.branch.repository;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.domain.StoreStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;

public interface BranchDataAccess extends JpaRepository<Branch, Long> {
    Optional<Branch> findByIdAndDeletedAtIsNull(Long id);
    boolean existsByIdAndDeletedAtIsNull(Long id);
    List<Branch> findAllByDeletedAtIsNullOrderByIdAsc();

    // 해당 상태들의 지점 목록. 손님용 목록에서 승인 대기와 폐업 지점을 빼는 데 쓴다.
    List<Branch> findAllByStatusInAndDeletedAtIsNullOrderByIdAsc(List<StoreStatus> statuses);

    // 회원이 담당하는 지점 목록. 삭제된 지점은 제외한다.
    List<Branch> findAllByBranchAdminMemberIdAndDeletedAtIsNullOrderByIdAsc(Long branchAdminMemberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Branch b where b.id = :id and b.deletedAt is null")
    Optional<Branch> lockActiveBranch(@Param("id") Long id);

    // 거리 계산, 예약 가능 공간 존재 여부, 키워드·반경 조건을 DB에서 적용한 뒤 페이지 단위로 가져온다.
    // 좌표 간 거리는 지구 반지름 6,371km를 이용한 구면 거리식으로 계산한다.
    @Query(value = """
            select b.branch_id as id, b.branch_name as name, b.address as address,
                   b.phone_number as "phoneNumber", b.latitude as latitude, b.longitude as longitude,
                   b.status as status,
                   case when :latitude is null or :longitude is null then null else
                     6371.0 * acos(least(1.0, greatest(-1.0,
                       cos(radians(cast(:latitude as double precision))) * cos(radians(b.latitude)) *
                       cos(radians(b.longitude) - radians(cast(:longitude as double precision))) +
                       sin(radians(cast(:latitude as double precision))) * sin(radians(b.latitude))
                     ))) end as "distanceKm",
                   exists (select 1 from space s where s.branch_id = b.branch_id
                           and s.deleted_at is null and s.space_status = 'AVAILABLE'
                           and b.status = 'OPEN') as "reservationAvailable"
            from branch b
            where b.deleted_at is null
              and b.status in ('OPEN', 'CLOSED')
              and (:keyword is null or lower(b.branch_name) like concat('%', lower(cast(:keyword as text)), '%')
                   or lower(b.address) like concat('%', lower(cast(:keyword as text)), '%'))
              and (not :reservableOnly or exists (select 1 from space s where s.branch_id = b.branch_id
                   and s.deleted_at is null and s.space_status = 'AVAILABLE' and b.status = 'OPEN'))
              and (:radiusKm is null or (:latitude is not null and :longitude is not null and
                   6371.0 * acos(least(1.0, greatest(-1.0,
                     cos(radians(cast(:latitude as double precision))) * cos(radians(b.latitude)) *
                     cos(radians(b.longitude) - radians(cast(:longitude as double precision))) +
                     sin(radians(cast(:latitude as double precision))) * sin(radians(b.latitude))
                   ))) <= :radiusKm))
            -- 거리 정렬을 선택하지 않으면 지점 ID 순으로 안정적인 결과를 반환한다.
            -- 정렬식 안에서는 별명(distanceKm)을 쓸 수 없어 거리 계산식을 그대로 적는다.
            order by case when :sortByDistance then
                       6371.0 * acos(least(1.0, greatest(-1.0,
                         cos(radians(cast(:latitude as double precision))) * cos(radians(b.latitude)) *
                         cos(radians(b.longitude) - radians(cast(:longitude as double precision))) +
                         sin(radians(cast(:latitude as double precision))) * sin(radians(b.latitude))
                       ))) end asc nulls last, b.branch_id asc
            """,
            countQuery = """
            select count(*) from branch b
            where b.deleted_at is null
              and b.status in ('OPEN', 'CLOSED')
              and (:keyword is null or lower(b.branch_name) like concat('%', lower(cast(:keyword as text)), '%')
                   or lower(b.address) like concat('%', lower(cast(:keyword as text)), '%'))
              and (not :reservableOnly or exists (select 1 from space s where s.branch_id = b.branch_id
                   and s.deleted_at is null and s.space_status = 'AVAILABLE' and b.status = 'OPEN'))
              and (:radiusKm is null or (:latitude is not null and :longitude is not null and
                   6371.0 * acos(least(1.0, greatest(-1.0,
                     cos(radians(cast(:latitude as double precision))) * cos(radians(b.latitude)) *
                     cos(radians(b.longitude) - radians(cast(:longitude as double precision))) +
                     sin(radians(cast(:latitude as double precision))) * sin(radians(b.latitude))
                   ))) <= :radiusKm))
            """, nativeQuery = true)
    Page<BranchSearchProjection> search(@Param("keyword") String keyword,
                                        @Param("latitude") Double latitude,
                                        @Param("longitude") Double longitude,
                                        @Param("radiusKm") Double radiusKm,
                                        @Param("reservableOnly") boolean reservableOnly,
                                        @Param("sortByDistance") boolean sortByDistance,
                                        Pageable pageable);
}