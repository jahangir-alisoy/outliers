package com.outliers.repository.projection;

import java.time.LocalDate;

public record UserDay(Long userId, LocalDate day) {
}
