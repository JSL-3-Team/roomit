package com.roomit.roomit.branch.domain;

public enum StoreStatus {
    // 승인 대기. 지점 관리자가 등록한 뒤 ADMIN이 승인하기 전이며, 손님에게 보이지 않는다.
    PENDING,
    OPEN,
    CLOSED,
    TERMINATED
}
