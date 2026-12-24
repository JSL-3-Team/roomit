package com.roomit.roomit.member.repository;

import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberState;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {
    boolean existsByEmail(String email);

    Optional<Member> findByEmail(String email);

    boolean existsByIdAndState(long id, MemberState state);

    Page<Member> findByNameContainingIgnoreCase(
            String nameKeyword, Pageable pageable);

    Page<Member> findByEmailContainingIgnoreCase(
            String emailKeyword, Pageable pageable);

    Page<Member> findByPhoneNumberContainingIgnoreCase(
            String phoneNumberKeyword, Pageable pageable);

    Page<Member> findByNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrPhoneNumberContainingIgnoreCase(
            String nameKeyword, String emailKeyword, String phoneNumberKeyword, Pageable pageable);

    Page<Member> findByState(MemberState state, Pageable pageable);

    Page<Member> findByStateAndNameContainingIgnoreCase(MemberState state, String keyword, Pageable pageable);

    Page<Member> findByStateAndEmailContainingIgnoreCase(MemberState state, String keyword, Pageable pageable);

    Page<Member> findByStateAndPhoneNumberContainingIgnoreCase(MemberState state, String keyword, Pageable pageable);

    @Query("""
            select m from Member m
            where m.state = :state
              and (lower(m.name) like lower(concat('%', :keyword, '%'))
                or lower(m.email) like lower(concat('%', :keyword, '%'))
                or lower(m.phoneNumber) like lower(concat('%', :keyword, '%')))
            """)
    Page<Member> searchByStateAndKeyword(
            @Param("state") MemberState state, @Param("keyword") String keyword, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(@Param("id") long id);
}
