package com.outliers.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SubmissionRequest(@Size(max = 4000) String note,
                                @Size(max = 10) List<@NotBlank @Size(max = 1000) String> links,
                                @Size(max = 10) List<@Valid FileReference> files) {
}
