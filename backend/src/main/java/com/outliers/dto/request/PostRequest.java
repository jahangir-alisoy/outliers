package com.outliers.dto.request;

import com.outliers.util.enums.PostVisibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PostRequest(@Size(max = 5000) String content,
                          @NotNull PostVisibility visibility,
                          List<Long> viewerIds,
                          Long groupId,
                          @Size(max = 10) List<@Valid FileReference> files,
                          @Size(max = 5) List<@NotBlank @Size(max = 1000) String> links) {
}
