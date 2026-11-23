package ru.finance.core.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Wallet {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final UUID userId;
    private final Map<UUID, Category> categories = new LinkedHashMap<>();
    private final Map<UUID, Transaction> transactions = new LinkedHashMap<>();
    private final Map<UUID, BigDecimal> budgets = new LinkedHashMap<>();

    public Wallet(UUID userId) {
        this.userId = Objects.requireNonNull(userId, "Не указан владелец кошелька");
    }

    public void addCategory(Category category) {
        Objects.requireNonNull(category, "Не указана категория");

        if (categories.containsKey(category.getId())) {
            throw new IllegalArgumentException("Категория с таким идентификатором уже существует");
        }

        ensureCategoryNameAvailable(category);
        categories.put(category.getId(), category);
    }

    public Category getCategory(UUID categoryId) {
        Objects.requireNonNull(categoryId, "Не указан идентификатор категории");

        Category category = categories.get(categoryId);

        if (category == null) {
            throw new IllegalArgumentException("Категория не найдена: " + categoryId);
        }

        return category;
    }

    public void renameCategory(UUID categoryId, String newName) {
        Category current = getCategory(categoryId);
        Category renamed = current.withName(newName);

        ensureCategoryNameAvailable(renamed);
        categories.put(categoryId, renamed);
    }

    private void ensureCategoryNameAvailable(Category candidate) {
        boolean nameExists =
                categories.values().stream()
                        .filter(category -> !category.getId().equals(candidate.getId()))
                        .filter(category -> category.getType() == candidate.getType())
                        .anyMatch(
                                category ->
                                        category.getName().equalsIgnoreCase(candidate.getName()));

        if (nameExists) {
            throw new IllegalArgumentException(
                    "Категория с таким названием и типом уже существует");
        }
    }

    public void addTransaction(Transaction transaction) {
        Objects.requireNonNull(transaction, "Не указана операция");

        if (transactions.containsKey(transaction.getId())) {
            throw new IllegalArgumentException("Операция с таким идентификатором уже существует");
        }

        Category category = getCategory(transaction.getCategoryId());

        if (category.getType() != transaction.getType()) {
            throw new IllegalArgumentException("Тип операции не соответствует типу категории");
        }

        transactions.put(transaction.getId(), transaction);
    }

    public BigDecimal getTotalIncome() {
        return calculateTotal(TransactionType.INCOME);
    }

    public BigDecimal getTotalExpenses() {
        return calculateTotal(TransactionType.EXPENSE);
    }

    public BigDecimal getBalance() {
        return getTotalIncome().subtract(getTotalExpenses());
    }

    private BigDecimal calculateTotal(TransactionType type) {
        return transactions.values().stream()
                .filter(transaction -> transaction.getType() == type)
                .map(Transaction::getAmount)
                .reduce(ZERO, BigDecimal::add);
    }

    public void setBudget(UUID categoryId, BigDecimal limit) {
        Category category = getCategory(categoryId);

        if (category.getType() != TransactionType.EXPENSE) {
            throw new IllegalArgumentException(
                    "Бюджет можно установить только для категории расходов");
        }

        if (limit == null || limit.signum() < 0) {
            throw new IllegalArgumentException("Лимит бюджета должен быть неотрицательным");
        }

        BigDecimal normalizedLimit;

        try {
            normalizedLimit = limit.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Лимит бюджета не должен содержать доли копейки", exception);
        }

        budgets.put(categoryId, normalizedLimit);
    }

    public void removeBudget(UUID categoryId) {
        getCategory(categoryId);

        if (!budgets.containsKey(categoryId)) {
            throw new IllegalArgumentException("Для этой категории бюджет не установлен");
        }

        budgets.remove(categoryId);
    }

    public Optional<BigDecimal> getBudget(UUID categoryId) {
        getCategory(categoryId);
        return Optional.ofNullable(budgets.get(categoryId));
    }

    public BigDecimal getCategoryTotal(UUID categoryId) {
        getCategory(categoryId);

        return transactions.values().stream()
                .filter(transaction -> transaction.getCategoryId().equals(categoryId))
                .map(Transaction::getAmount)
                .reduce(ZERO, BigDecimal::add);
    }

    public Optional<BigDecimal> getRemainingBudget(UUID categoryId) {
        return getBudget(categoryId).map(limit -> limit.subtract(getCategoryTotal(categoryId)));
    }

    public void restoreFrom(Wallet snapshot) {
        Objects.requireNonNull(snapshot, "Не указан снимок кошелька");

        if (!userId.equals(snapshot.userId)) {
            throw new IllegalArgumentException("Снимок принадлежит другому пользователю");
        }

        if (snapshot == this) {
            return;
        }

        categories.clear();
        categories.putAll(snapshot.categories);

        transactions.clear();
        transactions.putAll(snapshot.transactions);

        budgets.clear();
        budgets.putAll(snapshot.budgets);
    }

    public UUID getUserId() {
        return userId;
    }

    public List<Category> getCategories() {
        return List.copyOf(categories.values());
    }

    public List<Transaction> getTransactions() {
        return List.copyOf(transactions.values());
    }

    public Map<UUID, BigDecimal> getBudgets() {
        return Map.copyOf(budgets);
    }
}
