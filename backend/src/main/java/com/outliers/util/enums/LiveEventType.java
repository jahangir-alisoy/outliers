package com.outliers.util.enums;

import java.util.Locale;

public enum LiveEventType {
    READY, MESSAGE, READ, TYPING;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
