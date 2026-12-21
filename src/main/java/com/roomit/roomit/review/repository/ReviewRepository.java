package com.roomit.roomit.review.repository;

import com.roomit.roomit.review.domain.Review;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    // 이 예약에 리뷰를 쓴 적이 있는지 (지운 리뷰도 포함 → 삭제 후 재작성 불가)
    boolean existsByReservationId(Long reservationId);

    // 삭제 안 된 리뷰 한 건 조회
    Optional<Review> findByIdAndDeletedAtIsNull(Long id);
}