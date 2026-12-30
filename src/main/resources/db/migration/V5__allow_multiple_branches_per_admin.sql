-- 한 회원이 여러 지점을 담당할 수 있도록 중복 제한을 없앤다. 기존 데이터는 그대로 유지된다.
ALTER TABLE branch DROP CONSTRAINT IF EXISTS branch_branch_admin_member_id_key;
ALTER TABLE branch DROP CONSTRAINT IF EXISTS uk_branch_admin_member_id;

-- UNIQUE와 함께 사라지는 인덱스를 대신한다. 담당 지점을 찾을 때 사용한다.
CREATE INDEX idx_branch_admin_member ON branch(branch_admin_member_id);
