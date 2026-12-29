package com.roomit.roomit.review.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.global.storage.ImageStorageService;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.review.domain.Review;
import com.roomit.roomit.review.domain.ReviewImage;
import com.roomit.roomit.review.exception.ReviewErrorCode;
import com.roomit.roomit.review.repository.ReviewRepository;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReviewImageServiceTest {

    @Autowired private ReviewImageService reviewImageService;
    @Autowired private ReviewRepository reviewRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private BranchDataAccess branchDataAccess;
    @Autowired private SpaceDataAccess spaceDataAccess;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;

    // 실제 저장소 대신 가짜를 사용
    @MockitoBean
    private ImageStorageService storage;

    private Long memberId;
    private Long reviewId;

    @BeforeEach
    void setUp() {
        memberId = TestData.saveMember(memberRepository);
        Branch branch = branchDataAccess.save(Branch.create("테스트 지점", "서울시 테스트구",
                null, new BigDecimal("37.5000000"), new BigDecimal("127.0000000")));
        Space space = spaceDataAccess.saveAndFlush(Space.create(branch, "방A", 4, 15000L));
        OffsetDateTime end = OffsetDateTime.now().minusHours(1);
        Reservation reservation = reservationRepository.save(Reservation.createPending(
                memberId, space.getId(), end.minusHours(1), end, 2, null, 15000L, 15000L));
        reviewId = reviewRepository.saveAndFlush(
                Review.create(reservation.getId(), branch.getId(), memberId, 5, "좋아요")).getId();
    }

    @Test
    @DisplayName("사진을 올리면 순서대로 저장된다")
    void addImages() {
        List<ReviewImage> added = reviewImageService.addImages(reviewId, memberId, List.of(jpg(), png()));

        assertThat(added).extracting(ReviewImage::getSortOrder).containsExactly(0, 1);
        assertThat(reviewImageService.findUrls(List.of(reviewId)).get(reviewId)).hasSize(2);
    }

    @Test
    @DisplayName("5장이 있으면 더 올릴 수 없다")
    void overLimit() {
        reviewImageService.addImages(reviewId, memberId, Collections.nCopies(5, jpg()));

        assertError(() -> reviewImageService.addImages(reviewId, memberId, List.of(jpg())),
                ReviewErrorCode.REVIEW_IMAGE_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("한 번에 6장은 올릴 수 없다")
    void sixAtOnce() {
        assertError(() -> reviewImageService.addImages(reviewId, memberId, Collections.nCopies(6, jpg())),
                ReviewErrorCode.REVIEW_IMAGE_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("GIF는 올릴 수 없다")
    void gif() {
        MultipartFile gif = new MockMultipartFile("files", "a.gif", "image/gif", "GIF89a......".getBytes());

        assertError(() -> reviewImageService.addImages(reviewId, memberId, List.of(gif)),
                ReviewErrorCode.INVALID_REVIEW_IMAGE);
    }

    @Test
    @DisplayName("남의 리뷰에는 올릴 수 없다")
    void otherMember() {
        assertError(() -> reviewImageService.addImages(reviewId, memberId + 1, List.of(jpg())),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("작성 후 5일이 지나면 올릴 수 없다")
    void periodPassed() {
        jdbcTemplate.update("update review set created_at = now() - interval '6 days' where review_id = ?",
                reviewId);
        entityManager.clear();   // 바뀐 작성일을 DB에서 다시 읽게 함

        assertError(() -> reviewImageService.addImages(reviewId, memberId, List.of(jpg())),
                ReviewErrorCode.REVIEW_EDIT_PERIOD_PASSED);
    }

    @Test
    @DisplayName("사진을 삭제할 수 있다")
    void deleteImage() {
        Long imageId = reviewImageService.addImages(reviewId, memberId, List.of(jpg())).getFirst().getId();

        reviewImageService.deleteImage(reviewId, imageId, memberId);

        assertThat(reviewImageService.findUrls(List.of(reviewId))).isEmpty();
    }

    private MultipartFile jpg() {
        return new MockMultipartFile("files", "a.jpg", "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0, 0, 0, 0, 0});
    }

    private MultipartFile png() {
        return new MockMultipartFile("files", "a.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0});
    }

    private void assertError(ThrowingCallable call, ReviewErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}