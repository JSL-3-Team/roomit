-- 지점 상태에 PENDING(승인 대기)을 추가한다. 기존 지점의 상태는 그대로 유지된다.
ALTER TABLE branch DROP CONSTRAINT IF EXISTS branch_status_check;
ALTER TABLE branch
    ADD CONSTRAINT branch_status_check
        CHECK (status IN ('PENDING', 'OPEN', 'CLOSED', 'TERMINATED'));
