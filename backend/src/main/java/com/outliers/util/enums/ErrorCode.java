package com.outliers.util.enums;

import java.util.Locale;

public enum ErrorCode {
    BAD_REQUEST,
    VALIDATION,
    UNAUTHORIZED,
    INVALID_CREDENTIALS,
    FORBIDDEN,
    NOT_CONNECTED,
    NOT_FOUND,
    CONFLICT,
    EMAIL_TAKEN,
    ALREADY_EXISTS,
    ALREADY_VERIFIED,
    CODE_EXPIRED,
    WRONG_CODE,
    TOO_MANY_ATTEMPTS,
    TOO_SOON,
    WRONG_PASSWORD,
    EMPTY_POST,
    NO_VIEWERS,
    NO_GROUP,
    BAD_LINK,
    EMPTY_SUBMISSION,
    MENTEE_REQUIRED,
    GOAL_SINGLE_MENTEE,
    GOAL_MISMATCH,
    NOTHING_TO_REMIND,
    NOT_MENTEE,
    NAME_REQUIRED,
    EMPTY_FILE,
    UNSUPPORTED_TYPE,
    UNSUPPORTED_FILE,
    FILE_TOO_LARGE,
    UPLOAD_FAILED,
    GENERIC;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
