package ru.finance.infrastructure.security;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import ru.finance.core.security.PasswordHasher;

public final class Pbkdf2PasswordHasher implements PasswordHasher {

    private static final String FORMAT = "pbkdf2-sha256";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    private static final int ITERATIONS = 600_000;
    private static final int SALT_LENGTH = 16;
    private static final int HASH_LENGTH = 256;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String hash(String password) {
        validatePassword(password);

        byte[] salt = new byte[SALT_LENGTH];
        random.nextBytes(salt);

        byte[] hash = derive(password, salt);

        return FORMAT
                + "$"
                + ITERATIONS
                + "$"
                + Base64.getEncoder().encodeToString(salt)
                + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    @Override
    public boolean matches(String password, String storedHash) {
        if (password == null
                || password.length() < 8
                || password.length() > 128
                || password.isBlank()
                || storedHash == null) {
            return false;
        }

        String[] parts = storedHash.split("\\$", -1);

        if (parts.length != 4
                || !FORMAT.equals(parts[0])
                || !Integer.toString(ITERATIONS).equals(parts[1])) {
            return false;
        }

        byte[] salt;
        byte[] expectedHash;

        try {
            salt = Base64.getDecoder().decode(parts[2]);
            expectedHash = Base64.getDecoder().decode(parts[3]);
        } catch (IllegalArgumentException exception) {
            return false;
        }

        if (salt.length != SALT_LENGTH || expectedHash.length != HASH_LENGTH / 8) {
            return false;
        }

        byte[] actualHash = derive(password, salt);

        return MessageDigest.isEqual(expectedHash, actualHash);
    }

    private byte[] derive(String password, byte[] salt) {
        char[] characters = password.toCharArray();
        PBEKeySpec specification = new PBEKeySpec(characters, salt, ITERATIONS, HASH_LENGTH);

        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);

            return factory.generateSecret(specification).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Не удалось выполнить хеширование пароля", exception);
        } finally {
            specification.clearPassword();
            Arrays.fill(characters, '\0');
        }
    }

    private void validatePassword(String password) {
        if (password == null
                || password.isBlank()
                || password.length() < 8
                || password.length() > 128) {
            throw new IllegalArgumentException(
                    "Пароль должен содержать от 8 до 128 символов "
                            + "и не должен состоять только из пробелов");
        }
    }
}
