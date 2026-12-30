package com.roomit.roomit.review.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.reservation.service.ReservationService;
import com.roomit.roomit.review.controller.dto.ReviewCommentResponse;
import com.roomit.roomit.review.controller.dto.ReviewCommentResponse.WriterType;
import com.roomit.roomit.review.domain.ReviewComment;
import com.roomit.roomit.review.exception.ReviewErrorCode;
import com.roomit.roomit.review.repository.ReviewCommentRepository;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional   // 테스트가 끝나면 DB 변경을 전부 되돌림
class ReviewCommentServiceTest {

    private static final String BRANCH_NAME = "댓글 테스트 지점";

    @Autowired private ReviewCommentService reviewCommentService;
    @Autowired private ReviewService reviewService;
    @Autowired private ReviewCommentRepository reviewCommentRepository;
    @Autowired private ReservationService reservationService;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private BranchDataAccess branchDataAccess;
    @Autowired private SpaceDataAccess spaceDataAccess;
    @Autowired private EntityManager entityManager;

    private Long authorId;        // 리뷰 글쓴이 (박민수)
    private Long adminId;         // 이 지점 관리자 (김철수)
    private Long otherId;         // 상관없는 일반 회원 (이영희)
    private Long otherAdminId;    // 다른 지점 관리자 (최지점)
    private Long spaceId;

    @BeforeEach
    void setUp() {
        authorId = saveMember("박민수", MemberRole.USER);
        adminId = saveMember("김철수", MemberRole.BRANCH_ADMIN);
        otherId = saveMember("이영희", MemberRole.USER);
        otherAdminId = saveMember("최지점", MemberRole.BRANCH_ADMIN);

        // 테스트 지점 (관리자 = 김철수) + 방
        Branch branch = saveBranch(BRANCH_NAME, adminId);
        spaceId = spaceDataAccess.saveAndFlush(Space.create(branch, "댓글 테스트 방", 4, 10000L)).getId();

        // 다른 지점 (관리자 = 최지점)
        saveBranch("다른 지점", otherAdminId);
    }

    // ===== 작성 =====

    @Test
    @DisplayName("리뷰 글쓴이 댓글 작성 -> 저장, 앞뒤 공백 제거")
    void createByAuthor() {
        Long reviewId = saveReview();

        ReviewComment comment = reviewCommentService.create(reviewId, authorId, "  에어컨이 약했어요  ");

        assertThat(comment.getId()).isNotNull();
        assertThat(comment.getReviewId()).isEqualTo(reviewId);
        assertThat(comment.getMemberId()).isEqualTo(authorId);
        assertThat(comment.getContent()).isEqualTo("에어컨이 약했어요");
        assertThat(comment.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("그 지점 관리자 댓글 작성 -> 저장")
    void createByBranchAdmin() {
        Long reviewId = saveReview();

        ReviewComment comment = reviewCommentService.create(reviewId, adminId, "점검했습니다!");

        assertThat(comment.getMemberId()).isEqualTo(adminId);
    }

    @Test
    @DisplayName("상관없는 회원 댓글 작성 -> COMMENT_NOT_ALLOWED")
    void createByOther() {
        Long reviewId = saveReview();

        assertError(() -> reviewCommentService.create(reviewId, otherId, "지나가다 댓글"),
                ReviewErrorCode.COMMENT_NOT_ALLOWED);
    }

    @Test
    @DisplayName("다른 지점 관리자 댓글 작성 -> COMMENT_NOT_ALLOWED")
    void createByOtherBranchAdmin() {
        Long reviewId = saveReview();

        assertError(() -> reviewCommentService.create(reviewId, otherAdminId, "다른 지점 관리자"),
                ReviewErrorCode.COMMENT_NOT_ALLOWED);
    }

    @Test
    @DisplayName("지운 리뷰에 댓글 작성 -> REVIEW_NOT_FOUND")
    void createOnDeletedReview() {
        Long reviewId = saveReview();
        reviewService.deleteMyReview(reviewId, authorId);

        assertError(() -> reviewCommentService.create(reviewId, authorId, "지운 리뷰"),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("없는 리뷰에 댓글 작성 -> REVIEW_NOT_FOUND")
    void createOnNotFoundReview() {
        assertError(() -> reviewCommentService.create(999_999_999L, authorId, "없는 리뷰"),
                ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    // ===== 개수 제한 =====

    @Test
    @DisplayName("글쓴이 댓글은 3개까지, 4번째는 COMMENT_LIMIT_EXCEEDED")
    void authorLimit() {
        Long reviewId = saveReview();
        reviewCommentService.create(reviewId, authorId, "1");
        reviewCommentService.create(reviewId, authorId, "2");
        reviewCommentService.create(reviewId, authorId, "3");

        assertError(() -> reviewCommentService.create(reviewId, authorId, "4"),
                ReviewErrorCode.COMMENT_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("지운 댓글은 개수에서 빠짐")
    void deletedCommentNotCounted() {
        Long reviewId = saveReview();
        reviewCommentService.create(reviewId, authorId, "1");
        reviewCommentService.create(reviewId, authorId, "2");
        Long third = reviewCommentService.create(reviewId, authorId, "3").getId();
        reviewCommentService.deleteMyComment(third, authorId);

        ReviewComment comment = reviewCommentService.create(reviewId, authorId, "다시 작성");

        assertThat(comment.getId()).isNotNull();
    }

    @Test
    @DisplayName("지점 관리자는 개수 제한 없음")
    void branchAdminNotLimited() {
        Long reviewId = saveReview();
        for (int i = 1; i <= 4; i++) {
            reviewCommentService.create(reviewId, adminId, "답글 " + i);
        }

        assertThat(reviewCommentService.findComments(reviewId).comments()).hasSize(4);
    }

    // ===== 목록 =====

    @Test
    @DisplayName("목록: 오래된 순, 글쓴이는 이름 가림(AUTHOR), 지점 관리자는 지점 이름(BRANCH_ADMIN)")
    void listShowsWriter() {
        Long reviewId = saveReview();
        Long first = reviewCommentService.create(reviewId, authorId, "에어컨이 약했어요").getId();
        Long second = reviewCommentService.create(reviewId, adminId, "점검했습니다!").getId();

        // 지점 관리자가 보는 화면
        List<ReviewCommentResponse> list = ReviewCommentResponse.listOf(
                reviewCommentService.findComments(reviewId), adminId);

        assertThat(list).extracting(ReviewCommentResponse::id).containsExactly(first, second);

        ReviewCommentResponse byAuthor = list.get(0);
        assertThat(byAuthor.writerType()).isEqualTo(WriterType.AUTHOR);
        assertThat(byAuthor.writerName()).isEqualTo("박**");
        assertThat(byAuthor.mine()).isFalse();

        ReviewCommentResponse byAdmin = list.get(1);
        assertThat(byAdmin.writerType()).isEqualTo(WriterType.BRANCH_ADMIN);
        assertThat(byAdmin.writerName()).isEqualTo(BRANCH_NAME);
        assertThat(byAdmin.mine()).isTrue();
    }

    @Test
    @DisplayName("목록: 상관없는 회원도 볼 수 있음 (mine은 전부 false)")
    void listByOther() {
        Long reviewId = saveReview();
        reviewCommentService.create(reviewId, authorId, "댓글");

        List<ReviewCommentResponse> list = ReviewCommentResponse.listOf(
                reviewCommentService.findComments(reviewId), otherId);

        assertThat(list).hasSize(1);
        assertThat(list.get(0).mine()).isFalse();
    }

    @Test
    @DisplayName("목록: 지운 댓글은 빠짐")
    void listWithoutDeleted() {
        Long reviewId = saveReview();
        Long kept = reviewCommentService.create(reviewId, authorId, "남길 댓글").getId();
        Long deleted = reviewCommentService.create(reviewId, authorId, "지울 댓글").getId();
        reviewCommentService.deleteMyComment(deleted, authorId);

        List<Long> ids = reviewCommentService.findComments(reviewId).comments().stream()
                .map(row -> row.comment().getId()).toList();

        assertThat(ids).containsExactly(kept);
    }

    @Test
    @DisplayName("목록: 지운 리뷰 -> REVIEW_NOT_FOUND")
    void listOnDeletedReview() {
        Long reviewId = saveReview();
        reviewService.deleteMyReview(reviewId, authorId);

        assertError(() -> reviewCommentService.findComments(reviewId), ReviewErrorCode.REVIEW_NOT_FOUND);
    }

    // ===== 수정 =====

    @Test
    @DisplayName("내 댓글 수정 -> 내용 바뀜")
    void updateMine() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, adminId, "처음 답글").getId();

        ReviewComment updated = reviewCommentService.update(commentId, adminId, "  고친 답글  ");

        assertThat(updated.getContent()).isEqualTo("고친 답글");
        assertThat(reload(commentId).getContent()).isEqualTo("고친 답글");
    }

    @Test
    @DisplayName("남의 댓글 수정 -> COMMENT_NOT_FOUND, 내용 그대로")
    void updateOthers() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, authorId, "글쓴이 댓글").getId();

        assertError(() -> reviewCommentService.update(commentId, adminId, "관리자가 고침"),
                ReviewErrorCode.COMMENT_NOT_FOUND);
        assertThat(reload(commentId).getContent()).isEqualTo("글쓴이 댓글");
    }

    @Test
    @DisplayName("지운 댓글 수정 -> COMMENT_NOT_FOUND")
    void updateDeleted() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, authorId, "지울 댓글").getId();
        reviewCommentService.deleteMyComment(commentId, authorId);

        assertError(() -> reviewCommentService.update(commentId, authorId, "고치기"),
                ReviewErrorCode.COMMENT_NOT_FOUND);
    }

    // ===== 삭제 =====

    @Test
    @DisplayName("내 댓글 삭제 -> 삭제 시각 기록")
    void deleteMine() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, authorId, "댓글").getId();

        reviewCommentService.deleteMyComment(commentId, authorId);

        assertThat(reload(commentId).getDeletedAt()).isNotNull();
    }

    @Test
    @DisplayName("남의 댓글 삭제 -> COMMENT_NOT_FOUND, 댓글 그대로")
    void deleteOthers() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, authorId, "글쓴이 댓글").getId();

        assertError(() -> reviewCommentService.deleteMyComment(commentId, adminId),
                ReviewErrorCode.COMMENT_NOT_FOUND);
        assertThat(reload(commentId).getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("관리자: 누구 댓글이든 삭제 가능")
    void deleteByAdmin() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, authorId, "댓글").getId();

        reviewCommentService.deleteByAdmin(commentId);

        assertThat(reload(commentId).getDeletedAt()).isNotNull();
    }

    @Test
    @DisplayName("관리자: 이미 지운 댓글 -> COMMENT_NOT_FOUND")
    void deleteByAdminTwice() {
        Long reviewId = saveReview();
        Long commentId = reviewCommentService.create(reviewId, authorId, "댓글").getId();
        reviewCommentService.deleteByAdmin(commentId);

        assertError(() -> reviewCommentService.deleteByAdmin(commentId), ReviewErrorCode.COMMENT_NOT_FOUND);
    }

    @Test
    @DisplayName("리뷰를 지우면 댓글도 같이 삭제됨")
    void deleteReviewAlsoDeletesComments() {
        Long reviewId = saveReview();
        Long byAuthor = reviewCommentService.create(reviewId, authorId, "글쓴이 댓글").getId();
        Long byAdmin = reviewCommentService.create(reviewId, adminId, "관리자 답글").getId();

        reviewService.deleteMyReview(reviewId, authorId);

        assertThat(reload(byAuthor).getDeletedAt()).isNotNull();
        assertThat(reload(byAdmin).getDeletedAt()).isNotNull();
    }

    // ===== 도우미 =====

    // 테스트용 회원 (이메일은 겹치지 않게 랜덤)
    private Long saveMember(String name, MemberRole role) {
        Member member = new Member(UUID.randomUUID() + "@test.com", name, "test-password", null);
        member.updateByAdmin(null, null, role, null);
        return memberRepository.saveAndFlush(member).getId();
    }

    // 테스트용 지점 + 지점 관리자 지정
    private Branch saveBranch(String name, Long branchAdminId) {
        Branch branch = Branch.create(name, "서울시 테스트구", null,
                new BigDecimal("37.5000000"), new BigDecimal("127.0000000"));
        branch.assignBranchAdmin(branchAdminId);
        return branchDataAccess.saveAndFlush(branch);
    }

    // 어제 이용이 끝난 확정 예약에 글쓴이(박민수)가 리뷰 작성
    private Long saveReview() {
        OffsetDateTime start = OffsetDateTime.now(ZoneId.of("Asia/Seoul"))
                .minusDays(1).truncatedTo(ChronoUnit.HOURS);
        Reservation reservation = reservationRepository.save(Reservation.createPending(
                authorId, spaceId, start, start.plusHours(1), 2, "댓글 테스트", 10000L, 10000L));
        reservationService.confirm(reservation.getId());
        entityManager.clear();   // confirm은 JPA 메모장을 안 비우므로 DB에서 다시 읽게

        return reviewService.create(authorId, reservation.getId(), 4, "리뷰 내용").getId();
    }

    // DB에서 다시 읽기
    private ReviewComment reload(Long commentId) {
        entityManager.clear();
        return reviewCommentRepository.findById(commentId).orElseThrow();
    }

    // 지정한 에러코드의 BusinessException이 나는지 확인
    private void assertError(ThrowingCallable call, ReviewErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}