package com.arivoliacademy.auth.domain;

import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * User ids: exactly 12 Crockford Base32 characters, e.g. {@code K7QM2XRP9F4D}. Uppercase only, without {@code I L O U}
 * so ids are easy to read out and type. 60 random bits per id.
 * Users created before this format keep their UUID ids.
 */
public final class UserIdGenerator {

    public static final int LENGTH = 12;

    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final Pattern FORMAT = Pattern.compile("^[0-9A-HJKMNP-TV-Z]{" + LENGTH + "}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private UserIdGenerator() {
    }

    public static String next() {
        long bits = RANDOM.nextLong();
        char[] id = new char[LENGTH];
        for (int index = 0; index < LENGTH; index++) {
            id[index] = ALPHABET[(int) (bits & 0x1F)];
            bits >>>= 5;
        }
        return new String(id);
    }

    public static boolean isValid(String id) {
        return id != null && FORMAT.matcher(id).matches();
    }
}
