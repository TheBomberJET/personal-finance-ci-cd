package ru.finance.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WalletTest {

    private final Wallet wallet = new Wallet(UUID.randomUUID());

    @Test
    void newWalletHasZeroBalanceAndEmptyHistory() {
        assertAll(
                () -> assertEquals(new BigDecimal("0.00"), wallet.getBalance()),
                () -> assertEquals(new BigDecimal("0.00"), wallet.getTotalIncome()),
                () -> assertEquals(new BigDecimal("0.00"), wallet.getTotalExpenses()),
                () -> assertTrue(wallet.getCategories().isEmpty()),
                () -> assertTrue(wallet.getTransactions().isEmpty()));
    }

    @Test
    void calculatesTotalsFromSpecificationExample() {
        Category salary = addCategory("Зарплата", TransactionType.INCOME);
        Category bonus = addCategory("Бонус", TransactionType.INCOME);
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        Category entertainment = addCategory("Развлечения", TransactionType.EXPENSE);
        Category utilities = addCategory("Коммунальные услуги", TransactionType.EXPENSE);
        Category taxi = addCategory("Такси", TransactionType.EXPENSE);

        addTransaction(salary, "20000");
        addTransaction(salary, "40000");
        addTransaction(bonus, "3000");

        addTransaction(food, "300");
        addTransaction(food, "500");
        addTransaction(entertainment, "3000");
        addTransaction(utilities, "3000");
        addTransaction(taxi, "1500");

        assertAll(
                () -> assertEquals(new BigDecimal("63000.00"), wallet.getTotalIncome()),
                () -> assertEquals(new BigDecimal("8300.00"), wallet.getTotalExpenses()),
                () -> assertEquals(new BigDecimal("54700.00"), wallet.getBalance()),
                () -> assertEquals(8, wallet.getTransactions().size()));
    }

    @Test
    void allowsExpensesToExceedIncome() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);

        addTransaction(food, "500");

        assertEquals(new BigDecimal("-500.00"), wallet.getBalance());
    }

    @Test
    void rejectsUnknownCategoryWithoutChangingWallet() {
        Transaction transaction =
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.EXPENSE,
                        UUID.randomUUID(),
                        new BigDecimal("100.00"),
                        LocalDate.of(2026, 1, 15),
                        "");

        assertThrows(IllegalArgumentException.class, () -> wallet.addTransaction(transaction));

        assertTrue(wallet.getTransactions().isEmpty());
        assertEquals(new BigDecimal("0.00"), wallet.getBalance());
    }

    @Test
    void rejectsTransactionWithWrongCategoryType() {
        Category salary = addCategory("Зарплата", TransactionType.INCOME);

        Transaction transaction =
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.EXPENSE,
                        salary.getId(),
                        new BigDecimal("100.00"),
                        LocalDate.of(2026, 1, 15),
                        "");

        assertThrows(IllegalArgumentException.class, () -> wallet.addTransaction(transaction));

        assertTrue(wallet.getTransactions().isEmpty());
    }

    @Test
    void rejectsDuplicateTransactionWithoutCountingItTwice() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        Transaction transaction = addTransaction(food, "100");

        assertThrows(IllegalArgumentException.class, () -> wallet.addTransaction(transaction));

        assertEquals(1, wallet.getTransactions().size());
        assertEquals(new BigDecimal("100.00"), wallet.getTotalExpenses());
    }

    @Test
    void rejectsDuplicateCategoryNameIgnoringCaseAndSpaces() {
        Category original = addCategory("Еда", TransactionType.EXPENSE);

        assertThrows(
                IllegalArgumentException.class,
                () -> addCategory("  еДА  ", TransactionType.EXPENSE));

        assertEquals(1, wallet.getCategories().size());
        assertEquals(original.getId(), wallet.getCategories().get(0).getId());
    }

    @Test
    void renamesCategoryWithoutBreakingTransactionHistory() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        Transaction transaction = addTransaction(food, "300");

        wallet.renameCategory(food.getId(), "Продукты");

        assertAll(
                () ->
                        assertEquals(
                                "Продукты",
                                wallet.getCategory(transaction.getCategoryId()).getName()),
                () -> assertEquals(new BigDecimal("300.00"), wallet.getTotalExpenses()),
                () -> assertEquals(1, wallet.getTransactions().size()));
    }

    @Test
    void rejectsRenameToExistingCategoryWithoutChangingNames() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        Category taxi = addCategory("Такси", TransactionType.EXPENSE);

        assertThrows(
                IllegalArgumentException.class, () -> wallet.renameCategory(taxi.getId(), "еда"));

        assertAll(
                () -> assertEquals("Еда", wallet.getCategory(food.getId()).getName()),
                () -> assertEquals("Такси", wallet.getCategory(taxi.getId()).getName()));
    }

    @Test
    void protectsCollectionsFromExternalChanges() {
        Category food = addCategory("Еда", TransactionType.EXPENSE);
        addTransaction(food, "100");

        assertAll(
                () ->
                        assertThrows(
                                UnsupportedOperationException.class,
                                () -> wallet.getCategories().clear()),
                () ->
                        assertThrows(
                                UnsupportedOperationException.class,
                                () -> wallet.getTransactions().clear()));

        assertEquals(1, wallet.getCategories().size());
        assertEquals(1, wallet.getTransactions().size());
        assertEquals(new BigDecimal("-100.00"), wallet.getBalance());
    }

    private Category addCategory(String name, TransactionType type) {
        Category category = new Category(UUID.randomUUID(), name, type);
        wallet.addCategory(category);
        return category;
    }

    private Transaction addTransaction(Category category, String amount) {
        Transaction transaction =
                new Transaction(
                        UUID.randomUUID(),
                        category.getType(),
                        category.getId(),
                        new BigDecimal(amount),
                        LocalDate.of(2026, 1, 15),
                        "");

        wallet.addTransaction(transaction);
        return transaction;
    }
}
