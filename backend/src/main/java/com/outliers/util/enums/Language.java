package com.outliers.util.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum Language {
    EN, RU, AZ;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Locale locale() {
        return Locale.forLanguageTag(code());
    }

    public static Optional<Language> find(String code) {
        return Arrays.stream(values()).filter(language -> language.code().equals(code)).findFirst();
    }

    public static Language of(String code) {
        return find(code).orElse(EN);
    }
}
