package com.outliers.dto.response;

import com.outliers.model.Post;
import com.outliers.util.enums.PostKind;

public record HighlightResponse(String title, String icon, UserSummaryResponse by) {
    public static HighlightResponse from(Post post) {
        if (post.getKind() == PostKind.POST) {
            return null;
        }
        return new HighlightResponse(post.getHighlightTitle(), post.getHighlightIcon(),
                UserSummaryResponse.from(post.getHighlightBy()));
    }
}
