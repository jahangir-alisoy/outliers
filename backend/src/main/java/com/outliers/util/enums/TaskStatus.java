package com.outliers.util.enums;

import java.util.Set;

public enum TaskStatus {
    TODO, IN_PROGRESS, SUBMITTED, DONE;

    public static Set<TaskStatus> open() {
        return Set.of(TODO, IN_PROGRESS);
    }
}
