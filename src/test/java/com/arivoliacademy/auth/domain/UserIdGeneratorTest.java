package com.arivoliacademy.auth.domain;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class UserIdGeneratorTest {

    @Test
    void idsAreExactlyTwelveCrockfordCharacters() {
        for (int i = 0; i < 1_000; i++) {
            String id = UserIdGenerator.next();
            assertThat(id).hasSize(12).matches("^[0-9A-HJKMNP-TV-Z]{12}$");
            assertThat(UserIdGenerator.isValid(id)).isTrue();
        }
    }

    @Test
    void idsDoNotRepeat() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 100_000; i++) {
            ids.add(UserIdGenerator.next());
        }
        assertThat(ids).hasSize(100_000);
    }

    @Test
    void uuidsAndMalformedIdsAreNotInTheNewFormat() {
        assertThat(UserIdGenerator.isValid("3f2a9c1e-7b4d-4e8a-9c2f-1a2b3c4d5e6f")).isFalse();
        assertThat(UserIdGenerator.isValid("k7qm2xrp9f4d")).isFalse();
        assertThat(UserIdGenerator.isValid("K7QM2XRP9F4I")).isFalse();
        assertThat(UserIdGenerator.isValid("K7QM-2XRP-9F4D")).isFalse();
        assertThat(UserIdGenerator.isValid("K7QM2XRP9F4")).isFalse();
        assertThat(UserIdGenerator.isValid(null)).isFalse();
    }
}
