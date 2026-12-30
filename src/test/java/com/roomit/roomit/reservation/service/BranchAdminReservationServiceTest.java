package com.roomit.roomit.reservation.service;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.exception.BranchErrorCode;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.branch.service.BranchActor;
import com.roomit.roomit.global.exception.BusinessException;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.reservation.domain.Reservation;
import com.roomit.roomit.reservation.repository.ReservationRepository;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;
import com.roomit.roomit.support.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BranchAdminReservationServiceTest {

    @Autowired
    private BranchAdminReservationService service;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private BranchDataAccess branchDataAccess;
    @Autowired
    private SpaceDataAccess spaceDataAccess;
    @Autowired
    private MemberRepository memberRepository;

    @Test
    @DisplayName("담당 지점 관리자는 자기 지점 예약만 조회")
    void ownBranchOnly() {
        Long adminId = TestData.saveMember(memberRepository);
        Branch mine = saveBranch("내 지점", adminId);
        Branch other = saveBranch("다른 지점", null);
        Reservation expected = saveReservation(mine);
        saveReservation(other);

        var result = service.findBranchReservations(
                mine.getId(), new BranchActor(adminId, false), ReservationSortType.LATEST, 0, 5);

        assertThat(result.getContent()).extracting(Reservation::getId)
                .containsExactly(expected.getId());
    }

    @Test
    @DisplayName("담당이 아닌 지점은 거절")
    void otherBranchRejected() {
        Long adminId = TestData.saveMember(memberRepository);
        Branch other = saveBranch("다른 지점", null);

        assertThatThrownBy(() -> service.findBranchReservations(
                other.getId(), new BranchActor(adminId, false), ReservationSortType.LATEST, 0, 5))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(BranchErrorCode.BRANCH_ADMIN_REQUIRED));
    }

    private Branch saveBranch(String name, Long adminId) {
        Branch branch = Branch.create(name, "서울시 테스트구", null,
                new BigDecimal("37.5000000"), new BigDecimal("127.0000000"));
        branch.assignBranchAdmin(adminId);
        return branchDataAccess.save(branch);
    }

    private Reservation saveReservation(Branch branch) {
        Space space = spaceDataAccess.saveAndFlush(Space.create(branch, "방", 4, 15000L));
        Long memberId = TestData.saveMember(memberRepository);
        OffsetDateTime start = OffsetDateTime.now().plusDays(1);
        return reservationRepository.saveAndFlush(Reservation.createPending(
                memberId, space.getId(), start, start.plusHours(1), 1, null, 15000L, 15000L));
    }
}