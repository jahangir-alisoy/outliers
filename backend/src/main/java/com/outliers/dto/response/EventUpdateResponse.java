package com.outliers.dto.response;

import com.outliers.model.EventUpdate;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Builder
public record EventUpdateResponse(Long id, UserSummaryResponse author, String content, List<FileResponse> files,
                                  LocalDate postedOn, Instant createdAt, boolean canDelete) {
    public static EventUpdateResponse from(EventUpdate update, boolean canDelete) {
        return EventUpdateResponse.builder()
                .id(update.getId())
                .author(UserSummaryResponse.from(update.getAuthor()))
                .content(update.getContent())
                .files(update.getFiles().stream().map(FileResponse::from).toList())
                .postedOn(update.getPostedOn())
                .createdAt(update.getCreatedAt())
                .canDelete(canDelete)
                .build();
    }
}
