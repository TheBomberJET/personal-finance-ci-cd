package ru.finance.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.finance.core.model.Category;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.TransferService;
import ru.finance.core.service.WalletService;
import ru.finance.infrastructure.persistence.JsonUserStorage;
import ru.finance.infrastructure.persistence.JsonWalletStorage;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.repository.PersistentWalletRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

class TransferIntegrationTest {

    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);

    @TempDir Path directory;

    @Test
    void transfersMoneyAndRestoresBothWalletsAfterRestart() throws IOException {
        UUID transferId;
        UUID aliceId;
        UUID bobId;

        try (TestApplication context = openApplication()) {
            User bob = prepareUsers(context);
            bobId = bob.getId();
            aliceId = context.application().getCurrentUser().getId();

            transferId =
                    context.transfers()
                            .transfer(aliceId, " BOB ", new BigDecimal("250"), DATE, "Обед");

            Wallet sender = context.application().getCurrentWallet();
            Wallet recipient = context.wallets().getOrCreateWallet(bobId);

            assertAll(
                    () -> assertEquals(new BigDecimal("750.00"), sender.getBalance()),
                    () -> assertEquals(new BigDecimal("250.00"), recipient.getBalance()),
                    () ->
                            assertEquals(
                                    new BigDecimal("1000.00"),
                                    sender.getBalance().add(recipient.getBalance())));
        }

        try (TestApplication restarted = openApplication()) {
            restarted.application().login("bob", "BobSecret123");

            Wallet recipient = restarted.application().getCurrentWallet();
            Transaction income = recipient.getTransactions().get(0);

            assertAll(
                    () -> assertEquals(bobId, recipient.getUserId()),
                    () -> assertEquals(new BigDecimal("250.00"), recipient.getTotalIncome()),
                    () -> assertEquals(transferId, income.getId()),
                    () -> assertEquals(TransactionType.INCOME, income.getType()),
                    () -> assertEquals(DATE, income.getDate()),
                    () -> assertTrue(income.getDescription().contains("alice")),
                    () -> assertTrue(income.getDescription().contains("Обед")));

            restarted.application().logout();
            restarted.application().login("alice", "AliceSecret123");

            Wallet sender = restarted.application().getCurrentWallet();

            Transaction expense =
                    sender.getTransactions().stream()
                            .filter(transaction -> transaction.getType() == TransactionType.EXPENSE)
                            .findFirst()
                            .orElseThrow();

            assertAll(
                    () -> assertEquals(aliceId, sender.getUserId()),
                    () -> assertEquals(new BigDecimal("750.00"), sender.getBalance()),
                    () -> assertEquals(new BigDecimal("250.00"), sender.getTotalExpenses()),
                    () -> assertEquals(transferId, expense.getId()),
                    () -> assertTrue(expense.getDescription().contains("bob")));
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "-1", "0.001"})
    void rejectsInvalidAmountWithoutAddingOperations(String amount) throws IOException {
        try (TestApplication context = openApplication()) {
            User bob = prepareUsers(context);
            User alice = context.application().getCurrentUser();

            BigDecimal value = amount == null ? null : new BigDecimal(amount);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> context.transfers().transfer(alice.getId(), "bob", value, DATE, ""));

            Wallet sender = context.application().getCurrentWallet();
            Wallet recipient = context.wallets().getOrCreateWallet(bob.getId());

            assertAll(
                    () -> assertEquals(new BigDecimal("1000.00"), sender.getBalance()),
                    () -> assertEquals(1, sender.getTransactions().size()),
                    () -> assertEquals(1, sender.getCategories().size()),
                    () -> assertTrue(recipient.getTransactions().isEmpty()),
                    () -> assertTrue(recipient.getCategories().isEmpty()));
        }
    }

    @Test
    void rejectsTransferToSelfIgnoringLoginCase() throws IOException {
        try (TestApplication context = openApplication()) {
            prepareUsers(context);
            User alice = context.application().getCurrentUser();

            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            context.transfers()
                                    .transfer(
                                            alice.getId(),
                                            " ALICE ",
                                            new BigDecimal("100"),
                                            DATE,
                                            ""));

            Wallet wallet = context.application().getCurrentWallet();

            assertEquals(new BigDecimal("1000.00"), wallet.getBalance());
            assertEquals(1, wallet.getTransactions().size());
            assertEquals(1, wallet.getCategories().size());
        }
    }

    @Test
    void rejectsUnknownRecipientWithoutChangingSender() throws IOException {
        try (TestApplication context = openApplication()) {
            prepareUsers(context);
            User alice = context.application().getCurrentUser();

            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            context.transfers()
                                    .transfer(
                                            alice.getId(),
                                            "unknown",
                                            new BigDecimal("100"),
                                            DATE,
                                            ""));

            Wallet wallet = context.application().getCurrentWallet();

            assertEquals(new BigDecimal("1000.00"), wallet.getBalance());
            assertEquals(1, wallet.getTransactions().size());
            assertEquals(1, wallet.getCategories().size());
        }
    }

    @Test
    void repeatedTransfersReuseCategories() throws IOException {
        try (TestApplication context = openApplication()) {
            User bob = prepareUsers(context);
            User alice = context.application().getCurrentUser();

            UUID firstId =
                    context.transfers()
                            .transfer(alice.getId(), "bob", new BigDecimal("100"), DATE, "");

            UUID secondId =
                    context.transfers()
                            .transfer(alice.getId(), "bob", new BigDecimal("200"), DATE, "");

            Wallet sender = context.application().getCurrentWallet();
            Wallet recipient = context.wallets().getOrCreateWallet(bob.getId());

            assertAll(
                    () -> assertNotEquals(firstId, secondId),
                    () -> assertEquals(new BigDecimal("700.00"), sender.getBalance()),
                    () -> assertEquals(new BigDecimal("300.00"), recipient.getBalance()),
                    () -> assertEquals(2, sender.getCategories().size()),
                    () -> assertEquals(1, recipient.getCategories().size()),
                    () -> assertEquals(3, sender.getTransactions().size()),
                    () -> assertEquals(2, recipient.getTransactions().size()));
        }
    }

    @Test
    void recipientLoadFailureDoesNotDebitSender() throws IOException {
        UUID bobId;

        try (TestApplication context = openApplication()) {
            User bob = prepareUsers(context);
            bobId = bob.getId();

            context.application().logout();
            context.application().login("bob", "BobSecret123");
        }

        Path bobFile = directory.resolve("wallets").resolve(bobId + ".json");

        Files.writeString(bobFile, "{ broken wallet", StandardCharsets.UTF_8);

        try (TestApplication context = openApplication()) {
            context.application().login("alice", "AliceSecret123");
            User alice = context.application().getCurrentUser();

            assertThrows(
                    UncheckedIOException.class,
                    () ->
                            context.transfers()
                                    .transfer(
                                            alice.getId(), "bob", new BigDecimal("100"), DATE, ""));

            Wallet sender = context.application().getCurrentWallet();

            assertAll(
                    () -> assertEquals(new BigDecimal("1000.00"), sender.getBalance()),
                    () -> assertEquals(new BigDecimal("0.00"), sender.getTotalExpenses()),
                    () -> assertEquals(1, sender.getTransactions().size()));
        }

        assertEquals("{ broken wallet", Files.readString(bobFile, StandardCharsets.UTF_8));
    }

    private User prepareUsers(TestApplication context) {
        context.application().register("alice", "AliceSecret123");
        User bob = context.application().register("bob", "BobSecret123");

        context.application().login("alice", "AliceSecret123");

        Wallet wallet = context.application().getCurrentWallet();

        Category salary = new Category(UUID.randomUUID(), "Зарплата", TransactionType.INCOME);
        wallet.addCategory(salary);

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.INCOME,
                        salary.getId(),
                        new BigDecimal("1000"),
                        DATE,
                        ""));

        return bob;
    }

    private TestApplication openApplication() throws IOException {
        InMemoryUserRepository users = new InMemoryUserRepository();

        JsonWalletStorage storage = new JsonWalletStorage(directory.resolve("wallets"));

        PersistentWalletRepository wallets = new PersistentWalletRepository(storage);

        WalletService walletService = new WalletService(users, wallets);

        ApplicationService application =
                new ApplicationService(
                        users,
                        wallets,
                        new JsonUserStorage(directory.resolve("users.json")),
                        storage,
                        new Pbkdf2PasswordHasher());

        application.start();

        return new TestApplication(
                application, new TransferService(users, walletService), walletService);
    }

    private record TestApplication(
            ApplicationService application, TransferService transfers, WalletService wallets)
            implements AutoCloseable {

        @Override
        public void close() throws IOException {
            application.close();
        }
    }
}
