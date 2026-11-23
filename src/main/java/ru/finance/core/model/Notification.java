package ru.finance.core.model;

import java.util.Objects;

public record Notification(NotificationType type, String message) {

    public Notification {
        Objects.requireNonNull(type, "Не указан тип оповещения");

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Сообщение оповещения не должно быть пустым");
        }
    }
}
