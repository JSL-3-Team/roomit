package com.roomit.roomit.review.service.dto;

import java.util.List;

// 댓글 목록 + 작성자 표시를 정하는 데 필요한 정보
// - reviewAuthorId: 리뷰 글쓴이 번호 (댓글 쓴 사람이 이 번호면 AUTHOR, 아니면 BRANCH_ADMIN)
// - branchName: 지점 관리자 댓글에 보여 줄 이름
public record ReviewCommentList(
        Long reviewAuthorId,
        String branchName,
        List<ReviewCommentWithWriter> comments
) {
}