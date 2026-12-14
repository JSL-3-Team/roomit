package com.roomit.roomit.branch.repository;

import com.roomit.roomit.branch.domain.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchDataAccess extends JpaRepository<Branch, Long> {
}
