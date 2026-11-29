package com.outliers.util.constants;

public final class ApiPaths {
    public static final String ALL = "/**";
    public static final String ERROR = "/error";
    public static final String AUTH = "/api/auth";
    public static final String AUTH_ALL = "/api/auth/**";
    public static final String ME = "/api/me";
    public static final String USERS = "/api/users";
    public static final String CONNECTIONS = "/api/connections";
    public static final String POSTS = "/api/posts";
    public static final String GROUPS = "/api/groups";
    public static final String TASKS = "/api/tasks";
    public static final String GOALS = "/api/goals";
    public static final String ACHIEVEMENTS = "/api/achievements";
    public static final String TRACK = "/api/track";
    public static final String CHAT = "/api/chat";
    public static final String UPLOADS = "/api/uploads";
    public static final String FILES = "/api/files";
    public static final String FILES_ALL = "/api/files/**";
    public static final String FILE_PREFIX = "/api/files/";
    public static final String BY_ID = "/{id}";
    public static final String STATUS = "/{id}/status";
    public static final String COMMENTS = "/{id}/comments";
    public static final String COMMENT_BY_ID = "/{id}/comments/{commentId}";
    public static final String BY_USER_ID = "/{userId}";
    public static final String FILE_PART = "file";

    private ApiPaths() {
    }
}
