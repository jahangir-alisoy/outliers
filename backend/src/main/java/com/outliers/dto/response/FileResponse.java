package com.outliers.dto.response;

import com.outliers.model.Attachment;

public record FileResponse(String url, String name, long size, String contentType) {
    public static FileResponse from(Attachment attachment) {
        return new FileResponse(attachment.getUrl(), attachment.getName(), attachment.getSizeBytes(),
                attachment.getContentType());
    }
}
