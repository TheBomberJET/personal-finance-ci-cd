package ru.finance.core.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public final class Transaction {

    private final UUID id;
    private final TransactionType type;
    private final UUID categoryId;
    private final BigDecimal amount;
    private final LocalDate date;
    private final String description;

    public Transaction(
            UUID id,
            TransactionType type,
            UUID categoryId,
            BigDecimal amount,
            LocalDate date,
            String description) {
        this.id = Objects.requireNonNull(id, "Не указан идентификатор операции");
        this.type = Objects.requireNonNull(type, "Не указан тип операции");
        this.categoryId = Objects.requireNonNull(categoryId, "Не указана категория операции");
        this.amount = validateAmount(amount);
        this.date = Objects.requireNonNull(date, "Не указана дата операции");
        this.description = description == null ? "" : description.strip();
    }

    private static BigDecimal validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Сумма операции должна быть больше нуля");
        }

        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Сумма операции не должна содержать доли копейки", exception);
        }
    }

    public UUID getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getDescription() {
        return description;
    }
}
