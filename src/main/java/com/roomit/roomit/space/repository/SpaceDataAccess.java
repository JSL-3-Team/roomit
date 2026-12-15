package com.roomit.roomit.space.repository;

import com.roomit.roomit.space.domain.Space;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SpaceDataAccess extends JpaRepository<Space, Long> {
    List<Space> findAllByBranch_IdAndDeletedAtIsNull(Long branchId);

    Optional<Space> findByIdAndDeletedAtIsNull(Long id);
}