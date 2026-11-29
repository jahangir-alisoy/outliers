package com.outliers.dto.response;

import com.outliers.model.Submission;
import com.outliers.util.enums.SubmissionOutcome;
import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record SubmissionResponse(Long id, String note, List<String> links, List<FileResponse> files,
                                 Instant createdAt, SubmissionOutcome outcome, String feedback, Instant reviewedAt) {
    public static SubmissionResponse from(Submission submission) {
        return SubmissionResponse.builder()
                .id(submission.getId())
                .note(submission.getNote())
                .links(List.copyOf(submission.getLinks()))
                .files(submission.getFiles().stream().map(FileResponse::from).toList())
                .createdAt(submission.getCreatedAt())
                .outcome(submission.getOutcome())
                .feedback(submission.getFeedback())
                .reviewedAt(submission.getReviewedAt())
                .build();
    }
}
