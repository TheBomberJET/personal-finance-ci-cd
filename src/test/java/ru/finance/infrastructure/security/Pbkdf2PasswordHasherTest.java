package ru.finance.infrastructure.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class Pbkdf2PasswordHasherTest {

    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher();

    @Test
    void hashesPasswordAndAcceptsCorrectPassword() {
        String password = "Secret123";
        String hash = hasher.hash(password);

        assertNotEquals(password, hash);
        assertTrue(hasher.matches(password, hash));
    }

    @Test
    void rejectsIncorrectPassword() {
        String hash = hasher.hash("Secret123");

        assertFalse(hasher.matches("Another123", hash));
    }

    @Test
    void producesDifferentHashesForSamePassword() {
        String firstHash = hasher.hash("Secret123");
        String secondHash = hasher.hash("Secret123");

        assertAll(
                () -> assertNotEquals(firstHash, secondHash),
                () -> assertTrue(hasher.matches("Secret123", firstHash)),
                () -> assertTrue(hasher.matches("Secret123", secondHash)));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "plain-text",
                "pbkdf2-sha256$1$AA==$AA==",
                "pbkdf2-sha256$600000$!!!$!!!",
                "pbkdf2-sha256$600000$AA==$AA==",
                "pbkdf2-sha256$600000$"
            })
    void rejectsMalformedStoredHash(String storedHash) {
        assertFalse(hasher.matches("Secret123", storedHash));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "short"})
    void rejectsInvalidPasswordWhenHashing(String password) {
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(password));
    }

    @Test
    void rejectsPasswordLongerThanAllowed() {
        String password = "a".repeat(129);

        assertThrows(IllegalArgumentException.class, () -> hasher.hash(password));
    }

    @Test
    void preservesPasswordCaseAndSpaces() {
        String password = "  Secret123  ";
        String hash = hasher.hash(password);

        assertAll(
                () -> assertTrue(hasher.matches(password, hash)),
                () -> assertFalse(hasher.matches("Secret123", hash)),
                () -> assertFalse(hasher.matches("  secret123  ", hash)));
    }
}
