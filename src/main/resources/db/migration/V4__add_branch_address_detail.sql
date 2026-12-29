-- 지점의 상세주소 (예: 3층 301호). 선택 입력이라 비워둘 수 있고, 기존 지점은 NULL로 유지된다.
ALTER TABLE branch
    ADD COLUMN address_detail VARCHAR(100);
