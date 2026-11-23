package ru.finance.core.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import ru.finance.core.model.Category;
import ru.finance.core.model.StatisticsSummary;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

public final class StatisticsService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public StatisticsSummary summarize(Wallet wallet) {
        return summarize(wallet, Set.of(), null, null);
    }

    public StatisticsSummary summarize(
            Wallet wallet, Collection<UUID> categoryIds, LocalDate from, LocalDate to) {
        Objects.requireNonNull(wallet, "Не указан кошелёк");
        Objects.requireNonNull(categoryIds, "Не указан список категорий");

        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Начальная дата не должна быть позже конечной");
        }

        Set<UUID> selectedIds = new LinkedHashSet<>();

        for (UUID categoryId : categoryIds) {
            Objects.requireNonNull(categoryId, "Не указан идентификатор категории");

            wallet.getCategory(categoryId);
            selectedIds.add(categoryId);
        }

        if (categoryIds.isEmpty()) {
            for (Category category : wallet.getCategories()) {
                selectedIds.add(category.getId());
            }
        }

        Map<UUID, BigDecimal> totalsByCategory = new LinkedHashMap<>();

        for (UUID categoryId : selectedIds) {
            totalsByCategory.put(categoryId, ZERO);
        }

        BigDecimal totalIncome = ZERO;
        BigDecimal totalExpenses = ZERO;
        int transactionCount = 0;

        for (Transaction transaction : wallet.getTransactions()) {
            if (!selectedIds.contains(transaction.getCategoryId())) {
                continue;
            }

            if (from != null && transaction.getDate().isBefore(from)) {
                continue;
            }

            if (to != null && transaction.getDate().isAfter(to)) {
                continue;
            }

            BigDecimal amount = transaction.getAmount();

            totalsByCategory.merge(transaction.getCategoryId(), amount, BigDecimal::add);

            if (transaction.getType() == TransactionType.INCOME) {
                totalIncome = totalIncome.add(amount);
            } else {
                totalExpenses = totalExpenses.add(amount);
            }

            transactionCount++;
        }

        return new StatisticsSummary(
                totalIncome, totalExpenses, totalsByCategory, transactionCount);
    }
}
