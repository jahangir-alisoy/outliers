package com.outliers.dto.response;

import com.outliers.model.Post;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.PostVisibility;
import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record PostResponse(Long id, UserSummaryResponse author, String content, List<FileResponse> files,
                           List<String> links, PostVisibility visibility, GroupReferenceResponse group,
                           List<UserSummaryResponse> viewers, int likes, boolean liked, long comments,
                           Instant createdAt, Instant editedAt, boolean mine, PostKind kind,
                           HighlightResponse highlight) {
    public static PostResponse from(Post post, Long viewerId, long comments) {
        boolean mine = post.isAuthor(viewerId);
        return PostResponse.builder()
                .id(post.getId())
                .author(UserSummaryResponse.from(post.getAuthor()))
                .content(post.getContent())
                .files(post.getFiles().stream().map(FileResponse::from).toList())
                .links(List.copyOf(post.getLinks()))
                .visibility(post.getVisibility())
                .group(GroupReferenceResponse.from(post.getGroup()))
                .viewers(mine ? post.getViewers().stream().map(UserSummaryResponse::from).toList() : List.of())
                .likes(post.getLikes().size())
                .liked(post.getLikes().stream().anyMatch(user -> user.getId().equals(viewerId)))
                .comments(comments)
                .createdAt(post.getCreatedAt())
                .editedAt(post.getEditedAt())
                .mine(mine)
                .kind(post.getKind())
                .highlight(HighlightResponse.from(post))
                .build();
    }
}
