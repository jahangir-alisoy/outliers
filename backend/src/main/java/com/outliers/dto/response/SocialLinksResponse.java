package com.outliers.dto.response;

import com.outliers.model.User;

public record SocialLinksResponse(String linkedin, String github, String instagram, String website) {
    public static SocialLinksResponse from(User user) {
        return new SocialLinksResponse(user.getLinkedin(), user.getGithub(), user.getInstagram(), user.getWebsite());
    }
}
