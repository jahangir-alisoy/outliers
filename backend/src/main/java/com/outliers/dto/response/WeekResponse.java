package com.outliers.dto.response;

import java.time.LocalDate;

public record WeekResponse(LocalDate start, int done) {
}
