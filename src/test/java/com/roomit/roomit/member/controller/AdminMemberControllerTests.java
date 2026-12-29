package com.roomit.roomit.member.controller;

import com.roomit.roomit.global.security.JwtTokenService;
import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.domain.MemberRole;
import com.roomit.roomit.member.domain.MemberState;
import com.roomit.roomit.member.controller.dto.MemberSearchField;
import com.roomit.roomit.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminMemberControllerTests {

    private static final String URL = "/api/admin/members";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Test
    void listsMatchingMembersByNameEmailOrPhoneAndFiltersByState() throws Exception {
        Member caller = createMember(UUID.randomUUID() + "@example.com", "Caller");
        String admin = bearer(caller, MemberRole.ADMIN);
        String keyword = "Test-" + UUID.randomUUID();
        String phoneMatch = "010-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Member emailMatch = createMember("member+" + keyword + "@example.com", "Email match", null);
        Member nameMatch = createMember(UUID.randomUUID() + "@example.com", keyword + " name", null);
        Member phoneMember = createMember(UUID.randomUUID() + "@example.com", "Phone match", phoneMatch);
        Member withdrawnMember = createMember(UUID.randomUUID() + "@example.com", "Withdrawn " + keyword, null);
        withdrawnMember.withdraw();
        Member newest = withdrawnMember;
        Member activeMember = createMember(UUID.randomUUID() + "@example.com", keyword + " active", null);

        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(5));
        String query = "  " + keyword.toUpperCase(Locale.ROOT) + "  ";
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, admin).param("keyword", query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(4))
                .andExpect(jsonPath("$.data.content[0].id").value(activeMember.getId()))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.hasNext").value(false));
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, admin)
                        .param("field", MemberSearchField.PHONE_NUMBER.name())
                        .param("keyword", phoneMatch.substring(phoneMatch.length() - 4)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(phoneMember.getId()));
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, admin)
                        .param("field", MemberSearchField.NAME.name())
                        .param("keyword", keyword).param("state", MemberState.WITHDRAWN.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(withdrawnMember.getId()));
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, admin)
                        .param("field", MemberSearchField.NAME.name())
                        .param("keyword", keyword).param("state", MemberState.ACTIVE.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[0].id").value(activeMember.getId()))
                .andExpect(jsonPath("$.data.totalElements").value(2));
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, admin).param("state", "INVALID"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void restrictsBothEndpointsToAdminsAndCanLookUpWithdrawnMembers() throws Exception {
        Member caller = createMember(UUID.randomUUID() + "@example.com", "Caller");
        Member target = createMember(UUID.randomUUID() + "@example.com", "Withdrawn member");
        target.withdraw();
        memberRepository.flush();

        String detail = URL + "/" + target.getId();
        for (String path : new String[]{URL, detail}) {
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(caller, MemberRole.USER)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(caller, MemberRole.BRANCH_ADMIN)))
                    .andExpect(status().isForbidden());
        }

        String admin = bearer(caller, MemberRole.ADMIN);
        mockMvc.perform(get(detail).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(target.getEmail()))
                .andExpect(jsonPath("$.data.state").value("WITHDRAWN"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
        mockMvc.perform(get(URL + "/" + Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNotFound());
    }

    private Member createMember(String email, String name, String phoneNumber) {
        return memberRepository.save(new Member(email, name, "unused-password-hash", phoneNumber));
    }

    private Member createMember(String email, String name) {
        return createMember(email, name, null);
    }

    private String bearer(Member caller, MemberRole role) {
        return "Bearer " + jwtTokenService.issueAccessToken(caller.getId(), role.name(), 0L).getTokenValue();
    }
}
