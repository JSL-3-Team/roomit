-- 한 지점에 BRANCH_ADMIN 회원 한 명을 연결한다.
-- nullable이므로 기존 지점과 미배정 지점은 null로 유지할 수 있다.
-- UNIQUE는 한 관리자 계정이 여러 지점에 배정되는 것을 방지한다.
ALTER TABLE branch
    ADD COLUMN branch_admin_member_id BIGINT;

ALTER TABLE branch
    ADD CONSTRAINT fk_branch_admin_member
        FOREIGN KEY (branch_admin_member_id) REFERENCES member (member_id),
    ADD CONSTRAINT uk_branch_admin_member_id
        UNIQUE (branch_admin_member_id);
