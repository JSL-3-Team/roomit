package com.roomit.roomit.space.repository;

import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.domain.SpaceImage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SpaceImageRepository extends JpaRepository<SpaceImage, Long> {
    List<SpaceImage> findBySpaceIdInOrderBySortOrderAscIdAsc(Collection<Long> spaceIds);
    List<SpaceImage> findBySpaceIdOrderBySortOrderAscIdAsc(Long spaceId);
    Optional<SpaceImage> findByIdAndSpaceId(Long id, Long spaceId);

    // 같은 공간의 사진 추가·삭제가 동시에 처리되지 않도록 공간을 잠근다.
    // URL의 지점에 속한 공간인지도 함께 확인한다. 삭제된 지점이나 공간이면 찾지 못한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Space s
            where s.id = :spaceId and s.deletedAt is null
              and s.branch.id in (select b.id from Branch b where b.id = :branchId and b.deletedAt is null)
            """)
    Optional<Space> lockActiveSpaceInBranch(@Param("spaceId") Long spaceId, @Param("branchId") Long branchId);

    // 손님에게 사진을 보여줄 수 있는 공간인지 확인한다. 공간이나 지점이 삭제됐으면 false
    @Query("""
            select count(s) > 0 from Space s
            where s.id = :spaceId and s.deletedAt is null and s.branch.deletedAt is null
            """)
    boolean existsActiveSpace(@Param("spaceId") Long spaceId);
}
