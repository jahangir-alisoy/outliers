package com.outliers.util.enums;

import java.util.Arrays;
import java.util.Locale;

public enum AchievementIcon {
    TROPHY, STAR, ROCKET, TARGET, FLAME, MEDAL, ZAP, CROWN, AWARD, GEM;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static String keyOrDefault(String key) {
        return Arrays.stream(values())
                .map(AchievementIcon::key)
                .filter(candidate -> candidate.equals(key))
                .findFirst()
                .orElse(TROPHY.key());
    }
}
