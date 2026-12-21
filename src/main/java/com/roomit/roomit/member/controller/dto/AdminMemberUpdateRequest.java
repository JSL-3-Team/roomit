package com.roomit.roomit.member.controller.dto;

import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminMemberUpdateRequest(
        @Size(max = 100)
        @Pattern(regexp = "(?sU).*\\S.*", message = "이름은 공백일 수 없습니다.")
        String name,
        @Size(max = 20)
        @Pattern(regexp = "(?sU).*\\S.*", message = "전화번호는 공백일 수 없습니다.")
        String phoneNumber,
        MemberRole role,
        MemberState state
) {
}
