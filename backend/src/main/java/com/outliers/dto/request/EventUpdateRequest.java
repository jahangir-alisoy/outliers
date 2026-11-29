package com.outliers.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record EventUpdateRequest(@Size(max = 2000) String content,
                                 @Size(max = 4) List<@Valid FileReference> files) {
}
