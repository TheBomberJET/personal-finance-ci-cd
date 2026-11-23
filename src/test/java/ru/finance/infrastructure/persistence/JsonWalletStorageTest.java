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

class JsonWalletStorageTest {

    @TempDir Path directory;

    @Test
    void returnsEmptyWhenWalletFileDoesNotExist() throws IOException {
        assertTrue(storage().load(UUID.randomUUID()).isEmpty());
    }

    @Test
    void savesAndLoadsEmptyWallet() throws IOException {
        Wallet original = new Wallet(UUID.randomUUID());

        storage().save(original);

        Wallet loaded = storage().load(original.getUserId()).orElseThrow();

        assertAll(
                () -> assertEquals(original.getUserId(), loaded.getUserId()),
                () -> assertTrue(loaded.getCategories().isEmpty()),
                () -> assertTrue(loaded.getTransactions().isEmpty()),
                () -> assertTrue(loaded.getBudgets().isEmpty()),
                () -> assertEquals(new BigDecimal("0.00"), loaded.getBalance()));
    }

    @Test
    void restoresAllWalletDataUsingNewStorageInstance() throws IOException {
        Wallet original = createWallet(UUID.randomUUID());

        storage().save(original);

        Wallet loaded = storage().load(original.getUserId()).orElseThrow();

        assertAll(
                () -> assertNotSame(original, loaded),
                () -> assertEquals(original.getUserId(), loaded.getUserId()),
                () -> assertEquals(new BigDecimal("1000.10"), loaded.getTotalIncome()),
                () -> assertEquals(new BigDecimal("300.25"), loaded.getTotalExpenses()),
                () -> assertEquals(new BigDecimal("699.85"), loaded.getBalance()),
                () -> assertEquals(original.getBudgets(), loaded.getBudgets()),
                () -> assertEquals(original.getCategories().size(), loaded.getCategories().size()),
                () ->
                        assertEquals(
                                original.getTransactions().size(),
                                loaded.getTransactions().size()));

        for (Category expected : original.getCategories()) {
            Category actual = loaded.getCategory(expected.getId());

            assertEquals(expected.getName(), actual.getName());
            assertEquals(expected.getType(), actual.getType());
        }

        for (int i = 0; i < original.getTransactions().size(); i++) {
            assertTransactionEquals(
                    original.getTransactions().get(i), loaded.getTransactions().get(i));
        }
    }

    @Test
    void replacesPreviouslySavedWallet() throws IOException {
        Wallet wallet = createWallet(UUID.randomUUID());
        storage().save(wallet);

        Category food =
                wallet.getCategories().stream()
                        .filter(category -> category.getType() == TransactionType.EXPENSE)
                        .findFirst()
                        .orElseThrow();

        wallet.renameCategory(food.getId(), "Продукты");
        wallet.setBudget(food.getId(), new BigDecimal("2000"));
        storage().save(wallet);

        Wallet loaded = storage().load(wallet.getUserId()).orElseThrow();

        assertAll(
                () -> assertEquals("Продукты", loaded.getCategory(food.getId()).getName()),
                () ->
                        assertEquals(
                                new BigDecimal("2000.00"),
                                loaded.getBudget(food.getId()).orElseThrow()),
                () -> assertEquals(2, loaded.getTransactions().size()));

        try (var files = Files.list(directory.resolve("wallets"))) {
            assertEquals(1L, files.count());
        }
    }

    @Test
    void storesDifferentUsersInSeparateFiles() throws IOException {
        Wallet first = createWallet(UUID.randomUUID());
        Wallet second = new Wallet(UUID.randomUUID());

        storage().save(first);
        storage().save(second);

        Wallet loadedFirst = storage().load(first.getUserId()).orElseThrow();

        Wallet loadedSecond = storage().load(second.getUserId()).orElseThrow();

        assertAll(
                () -> assertEquals(new BigDecimal("699.85"), loadedFirst.getBalance()),
                () -> assertEquals(new BigDecimal("0.00"), loadedSecond.getBalance()),
                () -> assertTrue(loadedSecond.getTransactions().isEmpty()),
                () -> assertNotEquals(loadedFirst.getUserId(), loadedSecond.getUserId()));
    }

    @Test
    void rejectsFileBelongingToAnotherUser() throws IOException {
        Wallet wallet = createWallet(UUID.randomUUID());
        storage().save(wallet);

        JsonObject root = readJson(wallet.getUserId());
        root.addProperty("userId", UUID.randomUUID().toString());
        writeJson(wallet.getUserId(), root);

        assertThrows(IOException.class, () -> storage().load(wallet.getUserId()));
    }

    @Test
    void reportsMalformedJsonInsteadOfReturningEmptyWallet() throws IOException {
        UUID userId = UUID.randomUUID();

        Files.createDirectories(directory.resolve("wallets"));
        Files.writeString(walletFile(userId), "{ broken json", StandardCharsets.UTF_8);

        assertThrows(IOException.class, () -> storage().load(userId));
    }

    @Test
    void rejectsMissingRequiredField() throws IOException {
        Wallet wallet = createWallet(UUID.randomUUID());
        storage().save(wallet);

        JsonObject root = readJson(wallet.getUserId());
        root.remove("categories");
        writeJson(wallet.getUserId(), root);

        assertThrows(IOException.class, () -> storage().load(wallet.getUserId()));
    }

    @Test
    void rejectsUnsupportedFormat() throws IOException {
        Wallet wallet = createWallet(UUID.randomUUID());
        storage().save(wallet);

        JsonObject root = readJson(wallet.getUserId());
        root.addProperty("format", "unknown-format");
        writeJson(wallet.getUserId(), root);

        assertThrows(IOException.class, () -> storage().load(wallet.getUserId()));
    }

    @Test
    void rejectsInvalidTransactionAmountFromFile() throws IOException {
        Wallet wallet = createWallet(UUID.randomUUID());
        storage().save(wallet);

        JsonObject root = readJson(wallet.getUserId());
        root.getAsJsonArray("transactions").get(0).getAsJsonObject().addProperty("amount", "-100");

        writeJson(wallet.getUserId(), root);

        assertThrows(IOException.class, () -> storage().load(wallet.getUserId()));
    }

    @Test
    void rejectsTransactionReferencingUnknownCategory() throws IOException {
        Wallet wallet = createWallet(UUID.randomUUID());
        storage().save(wallet);

        JsonObject root = readJson(wallet.getUserId());
        root.getAsJsonArray("transactions")
                .get(0)
                .getAsJsonObject()
                .addProperty("categoryId", UUID.randomUUID().toString());

        writeJson(wallet.getUserId(), root);

        assertThrows(IOException.class, () -> storage().load(wallet.getUserId()));
    }

    @Test
    void reportsWriteFailureWhenDirectoryPathIsOccupiedByFile() throws IOException {
        Path occupiedPath = directory.resolve("occupied");
        Files.writeString(occupiedPath, "Это файл, а не папка");

        JsonWalletStorage invalidStorage = new JsonWalletStorage(occupiedPath);

        assertThrows(IOException.class, () -> invalidStorage.save(new Wallet(UUID.randomUUID())));
    }

    private JsonWalletStorage storage() {
        return new JsonWalletStorage(directory.resolve("wallets"));
    }

    private Path walletFile(UUID userId) {
        return directory.resolve("wallets").resolve(userId + ".json");
    }

    private JsonObject readJson(UUID userId) throws IOException {
        return JsonParser.parseString(Files.readString(walletFile(userId), StandardCharsets.UTF_8))
                .getAsJsonObject();
    }

    private void writeJson(UUID userId, JsonObject root) throws IOException {
        Files.writeString(walletFile(userId), root.toString(), StandardCharsets.UTF_8);
    }

    private Wallet createWallet(UUID userId) {
        Wallet wallet = new Wallet(userId);

        Category salary = new Category(UUID.randomUUID(), "Зарплата", TransactionType.INCOME);
        Category food = new Category(UUID.randomUUID(), "Еда", TransactionType.EXPENSE);

        wallet.addCategory(salary);
        wallet.addCategory(food);
        wallet.setBudget(food.getId(), new BigDecimal("1000.50"));

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.INCOME,
                        salary.getId(),
                        new BigDecimal("1000.10"),
                        LocalDate.of(2026, 1, 10),
                        "Зарплата за январь"));

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.EXPENSE,
                        food.getId(),
                        new BigDecimal("300.25"),
                        LocalDate.of(2026, 1, 15),
                        "Продукты: \"хлеб\"\nМагазин"));

        return wallet;
    }

    private void assertTransactionEquals(Transaction expected, Transaction actual) {
        assertAll(
                () -> assertEquals(expected.getId(), actual.getId()),
                () -> assertEquals(expected.getType(), actual.getType()),
                () -> assertEquals(expected.getCategoryId(), actual.getCategoryId()),
                () -> assertEquals(expected.getAmount(), actual.getAmount()),
                () -> assertEquals(expected.getDate(), actual.getDate()),
                () -> assertEquals(expected.getDescription(), actual.getDescription()));
    }
}
