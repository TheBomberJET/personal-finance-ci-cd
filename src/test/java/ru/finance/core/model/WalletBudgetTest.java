package ru.finance.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WalletBudgetTest {

    private final Wallet wallet = new Wallet(UUID.randomUUID());

    @Test
    void distinguishesMissingBudgetFromZeroLimit() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);

        assertTrue(wallet.getBudget(food.getId()).isEmpty());
        assertTrue(wallet.getRemainingBudget(food.getId()).isEmpty());

        wallet.setBudget(food.getId(), new BigDecimal("0"));

        assertEquals(new BigDecimal("0.00"), wallet.getBudget(food.getId()).orElseThrow());
        assertEquals(new BigDecimal("0.00"), wallet.getRemainingBudget(food.getId()).orElseThrow());
    }

    @Test
    void calculatesRemainingBudgetsFromSpecificationExample() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        Category entertainment = addCategory("Развлечения", TransactionType.EXPENSE);
        Category utilities = addCategory("Коммунальные услуги", TransactionType.EXPENSE);

        wallet.setBudget(food.getId(), new BigDecimal("4000"));
        wallet.setBudget(entertainment.getId(), new BigDecimal("3000"));
        wallet.setBudget(utilities.getId(), new BigDecimal("2500"));

        addTransaction(food, "300");
        addTransaction(food, "500");
        addTransaction(entertainment, "3000");
        addTransaction(utilities, "3000");

        assertAll(
                () ->
                        assertEquals(
                                new BigDecimal("3200.00"),
                                wallet.getRemainingBudget(food.getId()).orElseThrow()),
                () ->
                        assertEquals(
                                new BigDecimal("0.00"),
                                wallet.getRemainingBudget(entertainment.getId()).orElseThrow()),
                () ->
                        assertEquals(
                                new BigDecimal("-500.00"),
                                wallet.getRemainingBudget(utilities.getId()).orElseThrow()));
    }

    @Test
    void updatesBudgetWithoutChangingTransactions() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        wallet.setBudget(food.getId(), new BigDecimal("1000"));
        addTransaction(food, "300");

        wallet.setBudget(food.getId(), new BigDecimal("2000"));

        assertAll(
                () ->
                        assertEquals(
                                new BigDecimal("2000.00"),
                                wallet.getBudget(food.getId()).orElseThrow()),
                () ->
                        assertEquals(
                                new BigDecimal("1700.00"),
                                wallet.getRemainingBudget(food.getId()).orElseThrow()),
                () -> assertEquals(1, wallet.getTransactions().size()),
                () -> assertEquals(new BigDecimal("300.00"), wallet.getTotalExpenses()));
    }

    @Test
    void removesBudgetWithoutDeletingCategoryOrTransactions() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        wallet.setBudget(food.getId(), new BigDecimal("1000"));
        addTransaction(food, "300");

        wallet.removeBudget(food.getId());

        assertAll(
                () -> assertTrue(wallet.getBudget(food.getId()).isEmpty()),
                () -> assertTrue(wallet.getRemainingBudget(food.getId()).isEmpty()),
                () -> assertEquals(1, wallet.getCategories().size()),
                () -> assertEquals(1, wallet.getTransactions().size()),
                () ->
                        assertEquals(
                                new BigDecimal("300.00"), wallet.getCategoryTotal(food.getId())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "-0.01", "0.001", "100.999"})
    void rejectsInvalidLimitWithoutReplacingExistingBudget(String limit) {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        wallet.setBudget(food.getId(), new BigDecimal("1000"));

        assertThrows(
                IllegalArgumentException.class,
                () -> wallet.setBudget(food.getId(), new BigDecimal(limit)));

        assertEquals(new BigDecimal("1000.00"), wallet.getBudget(food.getId()).orElseThrow());
    }

    @Test
    void rejectsMissingLimit() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);

        assertThrows(IllegalArgumentException.class, () -> wallet.setBudget(food.getId(), null));

        assertTrue(wallet.getBudgets().isEmpty());
    }

    @Test
    void rejectsBudgetForIncomeCategory() {
        Category salary = addCategory("Зарплата", TransactionType.INCOME);

        assertThrows(
                IllegalArgumentException.class,
                () -> wallet.setBudget(salary.getId(), new BigDecimal("1000")));

        assertTrue(wallet.getBudgets().isEmpty());
    }

    @Test
    void rejectsUnknownCategory() {
        UUID unknownId = UUID.randomUUID();

        assertAll(
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> wallet.setBudget(unknownId, new BigDecimal("1000"))),
                () ->
                        assertThrows(
                                IllegalArgumentException.class, () -> wallet.getBudget(unknownId)),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> wallet.getRemainingBudget(unknownId)),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> wallet.getCategoryTotal(unknownId)),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> wallet.removeBudget(unknownId)));

        assertTrue(wallet.getBudgets().isEmpty());
    }

    @Test
    void rejectsRemovingBudgetThatWasNotSet() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);

        assertThrows(IllegalArgumentException.class, () -> wallet.removeBudget(food.getId()));
    }

    @Test
    void preservesBudgetAfterCategoryRename() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        wallet.setBudget(food.getId(), new BigDecimal("1000"));
        addTransaction(food, "300");

        wallet.renameCategory(food.getId(), "Продукты");

        assertAll(
                () -> assertEquals("Продукты", wallet.getCategory(food.getId()).getName()),
                () ->
                        assertEquals(
                                new BigDecimal("1000.00"),
                                wallet.getBudget(food.getId()).orElseThrow()),
                () ->
                        assertEquals(
                                new BigDecimal("700.00"),
                                wallet.getRemainingBudget(food.getId()).orElseThrow()));
    }

    @Test
    void calculatesCategoryTotalWithoutIncludingOtherCategories() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        Category taxi = addCategory("Такси", TransactionType.EXPENSE);
        Category salary = addCategory("Зарплата", TransactionType.INCOME);

        addTransaction(food, "100");
        addTransaction(food, "200");
        addTransaction(taxi, "500");
        addTransaction(salary, "10000");

        assertAll(
                () -> assertEquals(new BigDecimal("300.00"), wallet.getCategoryTotal(food.getId())),
                () -> assertEquals(new BigDecimal("500.00"), wallet.getCategoryTotal(taxi.getId())),
                () ->
                        assertEquals(
                                new BigDecimal("10000.00"),
                                wallet.getCategoryTotal(salary.getId())));
    }

    @Test
    void protectsBudgetsFromExternalChanges() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        wallet.setBudget(food.getId(), new BigDecimal("1000"));

        assertThrows(UnsupportedOperationException.class, () -> wallet.getBudgets().clear());

        assertEquals(new BigDecimal("1000.00"), wallet.getBudget(food.getId()).orElseThrow());
    }

    private Category addCategory(String name, TransactionType type) {
        Category category = new Category(UUID.randomUUID(), name, type);
        wallet.addCategory(category);
        return category;
    }

    private void addTransaction(Category category, String amount) {
        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        category.getType(),
                        category.getId(),
                        new BigDecimal(amount),
                        LocalDate.of(2026, 1, 15),
                        ""));
    }
}
