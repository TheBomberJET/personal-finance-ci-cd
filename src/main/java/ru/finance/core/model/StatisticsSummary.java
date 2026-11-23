package ru.finance.core.model;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record StatisticsSummary(
        BigDecimal totalIncome,
        BigDecimal totalExpenses,
        Map<UUID, BigDecimal> totalsByCategory,
        int transactionCount) {

    public StatisticsSummary {
        Objects.requireNonNull(totalIncome, "Не указана сумма доходов");
        Objects.requireNonNull(totalExpenses, "Не указана сумма расходов");
        Objects.requireNonNull(totalsByCategory, "Не указаны суммы по категориям");

        if (totalIncome.signum() < 0 || totalExpenses.signum() < 0) {
            throw new IllegalArgumentException(
                    "Суммы доходов и расходов не должны быть отрицательными");
        }

        if (transactionCount < 0) {
            throw new IllegalArgumentException("Количество операций не должно быть отрицательным");
        }

        totalsByCategory = Map.copyOf(totalsByCategory);
    }

    public BigDecimal getBalance() {
        return totalIncome.subtract(totalExpenses);
    }

    public boolean hasTransactions() {
        return transactionCount > 0;
    }
}
