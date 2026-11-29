package com.outliers.dto.request;

import jakarta.validation.constraints.Size;

import java.util.List;

public record GroupRequest(@Size(max = 60) String name, List<Long> memberIds) {
}
