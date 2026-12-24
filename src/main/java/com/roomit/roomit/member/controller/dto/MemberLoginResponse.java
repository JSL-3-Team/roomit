package com.roomit.roomit.member.controller.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.service.MemberTokenService.Tokens;

public record MemberLoginResponse(
        @JsonUnwrapped MemberResponse member,
        @JsonUnwrapped MemberTokenResponse tokens
) {
    public static MemberLoginResponse from(Member member, Tokens tokens) {
        return new MemberLoginResponse(MemberResponse.from(member), MemberTokenResponse.from(tokens));
    }

    @Override
    public String toString() {
        return "MemberLoginResponse[redacted]";
    }
}
