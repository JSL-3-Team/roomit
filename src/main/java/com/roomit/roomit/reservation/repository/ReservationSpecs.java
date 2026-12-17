package com.roomit.roomit.reservation.repository;

import com.roomit.roomit.reservation.domain.Reservation;
import org.springframework.data.jpa.domain.Specification;

public final class ReservationSpecs {

    private ReservationSpecs() {
    }

    // 회원 번호가 같은 예약 (개인 목록: 로그인한 회원 / 관리자: 검색한 회원)
    // memberId가 null이면 조건 없음 → 전체
    public static Specification<Reservation> memberIdEq(Long memberId) {
        return (root, query, cb) -> memberId == null
                ? null
                : cb.equal(root.get("memberId"), memberId);
    }
}