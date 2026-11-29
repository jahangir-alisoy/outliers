package com.outliers.dto.response;

import com.outliers.model.Connection;
import com.outliers.util.enums.ConnectionStatus;

import java.time.Instant;

public record ConnectionResponse(Long id, UserSummaryResponse user, ConnectionStatus status, boolean incoming,
                                 Instant createdAt) {
    public static ConnectionResponse from(Connection connection, Long viewerId) {
        return new ConnectionResponse(connection.getId(), UserSummaryResponse.from(connection.other(viewerId)),
                connection.getStatus(), !connection.isRequestedBy(viewerId), connection.getCreatedAt());
    }
}
