package com.librasphere.validation;

import java.security.SecureRandom;
import java.time.Year;
import java.util.Locale;

public final class CodeGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHANUM = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private CodeGenerator() {}

    public static String generateCode(String prefix) {
        StringBuilder sb = new StringBuilder(prefix)
                .append('-')
                .append(Year.now().getValue())
                .append('-');
        for (int i = 0; i < 6; i++) {
            sb.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }

    public static String toSlug(String input) {
        if (input == null) return "";
        return input.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
