package com.roomit.roomit.support;

import com.roomit.roomit.branch.domain.Branch;
import com.roomit.roomit.branch.repository.BranchDataAccess;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.repository.MemberRepository;
import com.roomit.roomit.space.domain.Space;
import com.roomit.roomit.space.repository.SpaceDataAccess;

import java.math.BigDecimal;
import java.util.UUID;

// 테스트에 필요한 데이터를 직접 만드는 도우미
// - DB에 원래 있던 데이터(1번 회원, 1번 방 등)에 기대지 않으려고 만듦
public final class TestData {

    private TestData() {
    }

    // 회원 하나 저장하고 번호를 돌려줌 (이메일은 겹치지 않게 무작위)
    public static Long saveMember(MemberRepository memberRepository) {
        return memberRepository.saveAndFlush(
                new Member(UUID.randomUUID() + "@test.com", "테스트회원", "test-password", null)).getId();
    }

    // 지점 + 방(4인실, 시간당 10,000원) 저장
    public static Space saveSpace(BranchDataAccess branchDataAccess, SpaceDataAccess spaceDataAccess) {
        Branch branch = branchDataAccess.save(Branch.create("테스트 지점", "서울시 테스트구",
                null, new BigDecimal("37.5000000"), new BigDecimal("127.0000000")));
        return spaceDataAccess.saveAndFlush(Space.create(branch, "테스트 방", 4, 10000L));
    }
}
