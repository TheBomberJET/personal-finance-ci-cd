package ru.finance.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.finance.core.model.Category;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.WalletStorage;
import ru.finance.core.service.ApplicationService;
import ru.finance.infrastructure.persistence.JsonUserStorage;
import ru.finance.infrastructure.persistence.JsonWalletStorage;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.repository.PersistentWalletRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

class ApplicationIntegrationTest {

    @TempDir Path directory;

    @Test
    void restoresAccountOperationsAndBudgetAfterLogoutAndRestart() throws IOException {
        User user;
        Category food;

        try (ApplicationService application = createApplication()) {
            application.start();
            user = application.register("alice", "AliceSecret123");
            application.login("alice", "AliceSecret123");

            Wallet wallet = application.getCurrentWallet();

            Category salary = addCategory(wallet, "Зарплата", TransactionType.INCOME);
            food = addCategory(wallet, "Еда", TransactionType.EXPENSE);

            addTransaction(wallet, salary, "1000");
            addTransaction(wallet, food, "300");
            wallet.setBudget(food.getId(), new BigDecimal("1000"));

            application.logout();

            assertFalse(application.isAuthenticated());
            assertTrue(Files.exists(directory.resolve("users.json")));
            assertTrue(Files.exists(walletFile(user.getId())));

            application.login("alice", "AliceSecret123");

            addTransaction(application.getCurrentWallet(), food, "50");
        }

        try (ApplicationService restarted = createApplication()) {
            restarted.start();
            restarted.login("ALICE", "AliceSecret123");

            Wallet restored = restarted.getCurrentWallet();

            assertAll(
                    () -> assertEquals(user.getId(), restarted.getCurrentUser().getId()),
                    () -> assertEquals(user.getId(), restored.getUserId()),
                    () -> assertEquals(new BigDecimal("1000.00"), restored.getTotalIncome()),
                    () -> assertEquals(new BigDecimal("350.00"), restored.getTotalExpenses()),
                    () -> assertEquals(new BigDecimal("650.00"), restored.getBalance()),
                    () ->
                            assertEquals(
                                    new BigDecimal("650.00"),
                                    restored.getRemainingBudget(food.getId()).orElseThrow()),
                    () -> assertEquals("Еда", restored.getCategory(food.getId()).getName()),
                    () -> assertEquals(3, restored.getTransactions().size()));
        }
    }

    @Test
    void preservesSeparateUserWalletsAfterRestart() throws IOException {
        try (ApplicationService application = createApplication()) {
            application.start();
            application.register("alice", "AliceSecret123");
            application.register("bob", "BobSecret123");

            application.login("alice", "AliceSecret123");

            Wallet aliceWallet = application.getCurrentWallet();
            Category food = addCategory(aliceWallet, "Еда", TransactionType.EXPENSE);
            addTransaction(aliceWallet, food, "100");
            aliceWallet.setBudget(food.getId(), new BigDecimal("200"));

            application.logout();
            application.login("bob", "BobSecret123");

            Wallet bobWallet = application.getCurrentWallet();
            Category salary = addCategory(bobWallet, "Зарплата", TransactionType.INCOME);
            addTransaction(bobWallet, salary, "2000");
        }

        try (ApplicationService restarted = createApplication()) {
            restarted.start();
            restarted.login("alice", "AliceSecret123");

            Wallet aliceWallet = restarted.getCurrentWallet();

            assertEquals(new BigDecimal("-100.00"), aliceWallet.getBalance());
            assertEquals(1, aliceWallet.getBudgets().size());
            assertEquals("Еда", aliceWallet.getCategories().get(0).getName());

            restarted.logout();
            restarted.login("bob", "BobSecret123");

            Wallet bobWallet = restarted.getCurrentWallet();

            assertAll(
                    () -> assertNotEquals(aliceWallet.getUserId(), bobWallet.getUserId()),
                    () -> assertEquals(new BigDecimal("2000.00"), bobWallet.getBalance()),
                    () -> assertTrue(bobWallet.getBudgets().isEmpty()),
                    () -> assertEquals("Зарплата", bobWallet.getCategories().get(0).getName()));
        }
    }

    @Test
    void corruptedWalletPreventsLoginAndIsNotOverwritten() throws IOException {
        User user;

        try (ApplicationService application = createApplication()) {
            application.start();
            user = application.register("alice", "AliceSecret123");
            application.login("alice", "AliceSecret123");
        }

        Files.writeString(walletFile(user.getId()), "{ broken wallet", StandardCharsets.UTF_8);

        try (ApplicationService restarted = createApplication()) {
            restarted.start();

            assertThrows(
                    UncheckedIOException.class, () -> restarted.login("alice", "AliceSecret123"));

            assertFalse(restarted.isAuthenticated());

            assertThrows(IllegalStateException.class, () -> restarted.getCurrentWallet());
        }

        assertEquals(
                "{ broken wallet",
                Files.readString(walletFile(user.getId()), StandardCharsets.UTF_8));
    }

    @Test
    void corruptedUsersFilePreventsStartupAndIsNotOverwritten() throws IOException {
        Path file = directory.resolve("users.json");

        Files.writeString(file, "{ broken users", StandardCharsets.UTF_8);

        try (ApplicationService application = createApplication()) {
            assertThrows(IOException.class, application::start);

            assertThrows(
                    IllegalStateException.class,
                    () -> application.register("alice", "AliceSecret123"));
        }

        assertEquals("{ broken users", Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void failedSaveKeepsSessionAndAllowsRetry() throws IOException {
        AtomicBoolean failSaving = new AtomicBoolean(true);

        WalletStorage actualStorage = new JsonWalletStorage(directory.resolve("wallets"));

        WalletStorage controlledStorage =
                new WalletStorage() {
                    @Override
                    public void save(Wallet wallet) throws IOException {
                        if (failSaving.get()) {
                            throw new IOException("Тестовая ошибка записи");
                        }

                        actualStorage.save(wallet);
                    }

                    @Override
                    public Optional<Wallet> load(UUID userId) throws IOException {
                        return actualStorage.load(userId);
                    }
                };

        try (ApplicationService application = createApplication(controlledStorage)) {
            application.start();
            User user = application.register("alice", "AliceSecret123");
            application.login("alice", "AliceSecret123");

            Wallet wallet = application.getCurrentWallet();
            Category food = addCategory(wallet, "Еда", TransactionType.EXPENSE);
            addTransaction(wallet, food, "100");

            assertThrows(IOException.class, application::logout);

            assertAll(
                    () -> assertTrue(application.isAuthenticated()),
                    () -> assertEquals(user.getId(), application.getCurrentUser().getId()),
                    () ->
                            assertEquals(
                                    new BigDecimal("-100.00"),
                                    application.getCurrentWallet().getBalance()));

            assertThrows(IOException.class, application::close);
            assertTrue(application.isAuthenticated());

            failSaving.set(false);
            application.logout();

            assertFalse(application.isAuthenticated());
        }

        try (ApplicationService restarted = createApplication()) {
            restarted.start();
            restarted.login("alice", "AliceSecret123");

            assertEquals(new BigDecimal("-100.00"), restarted.getCurrentWallet().getBalance());
        }
    }

    private ApplicationService createApplication() {
        return createApplication(new JsonWalletStorage(directory.resolve("wallets")));
    }

    private ApplicationService createApplication(WalletStorage walletStorage) {
        return new ApplicationService(
                new InMemoryUserRepository(),
                new PersistentWalletRepository(walletStorage),
                new JsonUserStorage(directory.resolve("users.json")),
                walletStorage,
                new Pbkdf2PasswordHasher());
    }

    private Path walletFile(UUID userId) {
        return directory.resolve("wallets").resolve(userId + ".json");
    }

    private Category addCategory(Wallet wallet, String name, TransactionType type) {
        Category category = new Category(UUID.randomUUID(), name, type);
        wallet.addCategory(category);
        return category;
    }

    private void addTransaction(Wallet wallet, Category category, String amount) {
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
