package ru.finance.core.model;

import java.util.Objects;
import java.util.UUID;

public final class Category {

    private final UUID id;
    private final String name;
    private final TransactionType type;

    public Category(UUID id, String name, TransactionType type) {
        this.id = Objects.requireNonNull(id, "Не указан идентификатор категории");
        this.name = validateName(name);
        this.type = Objects.requireNonNull(type, "Не указан тип категории");
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Название категории не должно быть пустым");
        }

        return name.strip();
    }

    public Category withName(String newName) {
        return new Category(id, newName, type);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public TransactionType getType() {
        return type;
    }
}
