package com.outliers.dto.response;

import java.util.List;

public record ConnectionListResponse(List<ConnectionResponse> active, List<ConnectionResponse> incoming,
                                     List<ConnectionResponse> outgoing) {
}
