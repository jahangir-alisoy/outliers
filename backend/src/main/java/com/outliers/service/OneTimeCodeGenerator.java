package com.outliers.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class OneTimeCodeGenerator {
    private static final int BOUND = 1_000_000;
    private static final String FORMAT = "%06d";

    private final SecureRandom random = new SecureRandom();

    public String next() {
        return FORMAT.formatted(random.nextInt(BOUND));
    }
}
