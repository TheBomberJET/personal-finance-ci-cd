package ru.finance.core.model;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class User {

    private final UUID id;
    private final String login;
    private final String passwordHash;

    public User(UUID id, String login, String passwordHash) {
        this.id = Objects.requireNonNull(id, "Не указан идентификатор пользователя");
        this.login = normalizeLogin(login);

        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Не указан хеш пароля");
        }

        this.passwordHash = passwordHash;
    }

    public static String normalizeLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Логин не должен быть пустым");
        }

        String normalized = login.strip().toLowerCase(Locale.ROOT);

        if (!normalized.matches("[a-z0-9_]{3,32}")) {
            throw new IllegalArgumentException(
                    "Логин должен содержать от 3 до 32 символов: "
                            + "латинские буквы, цифры или знак подчёркивания");
        }

        return normalized;
    }

    public UUID getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
