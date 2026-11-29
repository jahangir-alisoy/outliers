package com.outliers.dto.response;

import com.outliers.model.MenteeGroup;

public record GroupReferenceResponse(Long id, String name) {
    public static GroupReferenceResponse from(MenteeGroup group) {
        return group == null ? null : new GroupReferenceResponse(group.getId(), group.getName());
    }
}
