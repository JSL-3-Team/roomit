package com.roomit.roomit.member.controller.dto;

import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;

import java.time.OffsetDateTime;

public record MemberResponse(
        Long id, String email, String name, String phoneNumber,
        MemberRole role, MemberState state, OffsetDateTime createdAt
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getEmail(), member.getName(),
                member.getPhoneNumber(), member.getRole(), member.getState(), member.getCreatedAt());
    }
}
