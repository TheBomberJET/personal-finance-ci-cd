package ru.finance.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.finance.core.model.Category;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

class JsonWalletExchangeTest {

    @TempDir Path directory;

    private final JsonWalletExchange exchange = new JsonWalletExchange();

    @Test
    void restoresExportedSnapshotReplacingLaterChanges() throws IOException {
        Wallet wallet = createWallet();
        Category food = expenseCategory(wallet);
        UUID originalExpenseId = wallet.getTransactions().get(1).getId();

        Path file = directory.resolve("exports").resolve("snapshot.json");
        exchange.exportWallet(wallet, file);

        wallet.renameCategory(food.getId(), "Новое название");
        wallet.setBudget(food.getId(), new BigDecimal("50"));

        Category bonus = new Category(UUID.randomUUID(), "Бонус", TransactionType.INCOME);
        wallet.addCategory(bonus);

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.INCOME,
                        bonus.getId(),
                        new BigDecimal("500"),
                        LocalDate.of(2026, 1, 20),
                        ""));

        exchange.importWallet(wallet, file);

        assertOriginalWallet(wallet);
        assertEquals(originalExpenseId, wallet.getTransactions().get(1).getId());

        JsonWalletStorage storage = new JsonWalletStorage(directory.resolve("wallets"));
        storage.save(wallet);

        Wallet restored = storage.load(wallet.getUserId()).orElseThrow();

        assertOriginalWallet(restored);
        assertEquals(wallet.getUserId(), restored.getUserId());
    }

    @Test
    void missingImportFileDoesNotChangeWallet() {
        Wallet wallet = createWallet();

        assertThrows(
                IOException.class,
                () -> exchange.importWallet(wallet, directory.resolve("missing.json")));

        assertOriginalWallet(wallet);
    }

    @Test
    void malformedJsonDoesNotChangeWallet() throws IOException {
        Wallet wallet = createWallet();
        Path file = directory.resolve("broken.json");

        Files.writeString(file, "{ broken json", StandardCharsets.UTF_8);

        assertThrows(IOException.class, () -> exchange.importWallet(wallet, file));

        assertOriginalWallet(wallet);
    }

    @Test
    void invalidBudgetDoesNotPartiallyApplyImportedData() throws IOException {
        Wallet wallet = createWallet();
        Path file = directory.resolve("invalid-budget.json");

        exchange.exportWallet(wallet, file);

        JsonObject root =
                JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))
                        .getAsJsonObject();

        root.getAsJsonArray("categories")
                .get(1)
                .getAsJsonObject()
                .addProperty("name", "Изменённая категория");

        root.getAsJsonArray("budgets").get(0).getAsJsonObject().addProperty("limit", "-100");

        Files.writeString(file, root.toString(), StandardCharsets.UTF_8);

        assertThrows(IOException.class, () -> exchange.importWallet(wallet, file));

        assertOriginalWallet(wallet);
    }

    @Test
    void rejectsAnotherUsersSnapshotWithoutChangingWallet() throws IOException {
        Wallet wallet = createWallet();
        Wallet anotherUsersWallet = new Wallet(UUID.randomUUID());
        Path file = directory.resolve("another-user.json");

        exchange.exportWallet(anotherUsersWallet, file);

        assertThrows(IOException.class, () -> exchange.importWallet(wallet, file));

        assertOriginalWallet(wallet);
    }

    @Test
    void emptySnapshotClearsOperationsCategoriesAndBudgets() throws IOException {
        Wallet wallet = createWallet();
        UUID ownerId = wallet.getUserId();

        Wallet emptySnapshot = new Wallet(ownerId);
        Path file = directory.resolve("empty.json");

        exchange.exportWallet(emptySnapshot, file);
        exchange.importWallet(wallet, file);

        assertAll(
                () -> assertEquals(ownerId, wallet.getUserId()),
                () -> assertTrue(wallet.getCategories().isEmpty()),
                () -> assertTrue(wallet.getTransactions().isEmpty()),
                () -> assertTrue(wallet.getBudgets().isEmpty()),
                () -> assertEquals(new BigDecimal("0.00"), wallet.getBalance()));
    }

    private Wallet createWallet() {
        Wallet wallet = new Wallet(UUID.randomUUID());

        Category salary = new Category(UUID.randomUUID(), "Зарплата", TransactionType.INCOME);
        Category food = new Category(UUID.randomUUID(), "Еда", TransactionType.EXPENSE);

        wallet.addCategory(salary);
        wallet.addCategory(food);
        wallet.setBudget(food.getId(), new BigDecimal("1000"));

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.INCOME,
                        salary.getId(),
                        new BigDecimal("1000"),
                        LocalDate.of(2026, 1, 10),
                        "Зарплата"));

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.EXPENSE,
                        food.getId(),
                        new BigDecimal("300"),
                        LocalDate.of(2026, 1, 15),
                        "Продукты"));

        return wallet;
    }

    private Category expenseCategory(Wallet wallet) {
        return wallet.getCategories().stream()
                .filter(category -> category.getType() == TransactionType.EXPENSE)
                .findFirst()
                .orElseThrow();
    }

    private void assertOriginalWallet(Wallet wallet) {
        Category food = expenseCategory(wallet);

        assertAll(
                () -> assertEquals(2, wallet.getCategories().size()),
                () -> assertEquals(2, wallet.getTransactions().size()),
                () -> assertEquals(1, wallet.getBudgets().size()),
                () -> assertEquals("Еда", food.getName()),
                () -> assertEquals(new BigDecimal("1000.00"), wallet.getTotalIncome()),
                () -> assertEquals(new BigDecimal("300.00"), wallet.getTotalExpenses()),
                () -> assertEquals(new BigDecimal("700.00"), wallet.getBalance()),
                () ->
                        assertEquals(
                                new BigDecimal("1000.00"),
                                wallet.getBudget(food.getId()).orElseThrow()),
                () ->
                        assertEquals(
                                new BigDecimal("700.00"),
                                wallet.getRemainingBudget(food.getId()).orElseThrow()));
    }
}
