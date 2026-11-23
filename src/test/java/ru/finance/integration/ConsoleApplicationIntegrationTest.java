package ru.finance.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.finance.cli.ConsoleApplication;
import ru.finance.cli.ConsoleIO;
import ru.finance.core.model.Category;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.UserRepository;
import ru.finance.core.repository.WalletRepository;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.TransferService;
import ru.finance.core.service.WalletService;
import ru.finance.infrastructure.persistence.JsonUserStorage;
import ru.finance.infrastructure.persistence.JsonWalletExchange;
import ru.finance.infrastructure.persistence.JsonWalletStorage;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.repository.PersistentWalletRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

class ConsoleApplicationIntegrationTest {

    @TempDir Path directory;

    @Test
    void supportsHelpAndContinuesAfterUnknownOrUnauthorizedCommand() throws IOException {
        RunResult result = runScript(script("help", "wrong-command", "income", "exit"));

        assertAll(
                () -> assertTrue(result.output().contains("category-add")),
                () -> assertTrue(result.output().contains("Неизвестная команда")),
                () -> assertTrue(result.output().contains("Сначала войдите в аккаунт")),
                () -> assertTrue(result.output().contains("До свидания!")),
                () -> assertTrue(result.users().findAll().isEmpty()));
    }

    @Test
    void recordsFinancesFiltersStatisticsAndWritesReport() throws IOException {
        Path reportFile = directory.resolve("reports/student.txt");

        RunResult result =
                runScript(
                        script(
                                "register",
                                "student",
                                "Study12345",
                                "login",
                                "student",
                                "Study12345",
                                "category-add",
                                "1",
                                "Зарплата",
                                "category-add",
                                "2",
                                "Еда",
                                "income",
                                "1",
                                "10000",
                                "2026-11-23",
                                "Зарплата",
                                "budget-set",
                                "1",
                                "1000",
                                "expense",
                                "1",
                                "800,00",
                                "2026-11-23",
                                "Продукты",
                                "stats",
                                "1,2",
                                "2026-11-24",
                                "2026-11-24",
                                "report",
                                "",
                                "",
                                "",
                                reportFile.toString(),
                                "exit"));

        Wallet wallet = result.walletFor("student");
        Category food = expenseCategory(wallet);

        String report = Files.readString(reportFile, StandardCharsets.UTF_8);

        assertAll(
                () -> assertEquals(new BigDecimal("9200.00"), wallet.getBalance()),
                () -> assertEquals(2, wallet.getTransactions().size()),
                () ->
                        assertEquals(
                                new BigDecimal("200.00"),
                                wallet.getRemainingBudget(food.getId()).orElseThrow()),
                () -> assertTrue(result.output().contains("не менее 80%")),
                () -> assertTrue(result.output().contains("Количество операций: 0")),
                () -> assertTrue(report.contains("Доходы по выборке: 10000.00")),
                () -> assertTrue(report.contains("Расходы по выборке: 800.00")),
                () -> assertTrue(report.contains("Количество операций: 2")));
    }

    @Test
    void invalidInputDoesNotCreateOperationsOrStopCommandLoop() throws IOException {
        RunResult result =
                runScript(
                        script(
                                "register",
                                "student",
                                "Study12345",
                                "login",
                                "student",
                                "Wrong123",
                                "login",
                                "student",
                                "Study12345",
                                "category-add",
                                "2",
                                "Еда",
                                "category-add",
                                "2",
                                "",
                                "stats",
                                "999",
                                "expense",
                                "abc",
                                "expense",
                                "1",
                                "abc",
                                "expense",
                                "1",
                                "10",
                                "2026-02-30",
                                "history",
                                "exit"));

        Wallet wallet = result.walletFor("student");

        assertAll(
                () -> assertTrue(result.output().contains("Неверный логин или пароль")),
                () -> assertTrue(result.output().contains("Значение не должно быть пустым")),
                () -> assertTrue(result.output().contains("Категория с номером 999 не найдена")),
                () -> assertTrue(result.output().contains("Введите целое число")),
                () -> assertTrue(result.output().contains("Введите сумму числом")),
                () -> assertTrue(result.output().contains("Введите существующую дату")),
                () -> assertTrue(result.output().contains("Операций пока нет.")),
                () -> assertTrue(wallet.getTransactions().isEmpty()),
                () -> assertEquals(1, wallet.getCategories().size()),
                () -> assertEquals(new BigDecimal("0.00"), wallet.getBalance()));
    }

    @Test
    void endOfInputSavesDataWithoutAddingIncompleteOperation() throws IOException {
        RunResult result =
                runScript(
                        script(
                                "register",
                                "student",
                                "Study12345",
                                "login",
                                "student",
                                "Study12345",
                                "category-add",
                                "2",
                                "Еда",
                                "expense",
                                "1",
                                "100",
                                "2026-11-23"));

        Wallet wallet = result.walletFor("student");

        assertAll(
                () -> assertTrue(result.output().contains("Ввод завершён. Данные сохранены.")),
                () -> assertTrue(wallet.getTransactions().isEmpty()),
                () -> assertEquals(1, wallet.getCategories().size()),
                () -> assertTrue(Files.exists(directory.resolve("users.json"))),
                () ->
                        assertTrue(
                                Files.exists(
                                        directory
                                                .resolve("wallets")
                                                .resolve(wallet.getUserId() + ".json"))));
    }

    @Test
    void transfersThroughConsoleAndShowsRecipientsIncome() throws IOException {
        RunResult result =
                runScript(
                        script(
                                "register",
                                "alice",
                                "AliceSecret123",
                                "register",
                                "bob",
                                "BobSecret123",
                                "login",
                                "alice",
                                "AliceSecret123",
                                "category-add",
                                "1",
                                "Зарплата",
                                "income",
                                "1",
                                "1000",
                                "2026-11-23",
                                "",
                                "transfer",
                                "bob",
                                "250",
                                "2026-11-23",
                                "Обед",
                                "logout",
                                "login",
                                "bob",
                                "BobSecret123",
                                "history",
                                "exit"));

        Wallet alice = result.walletFor("alice");
        Wallet bob = result.walletFor("bob");

        assertAll(
                () -> assertEquals(new BigDecimal("750.00"), alice.getBalance()),
                () -> assertEquals(new BigDecimal("250.00"), bob.getBalance()),
                () -> assertTrue(result.output().contains("Перевод выполнен")),
                () -> assertTrue(result.output().contains("Перевод от пользователя alice. Обед")),
                () -> assertEquals(TransactionType.INCOME, bob.getTransactions().get(0).getType()));
    }

    @Test
    void exportsCancelsImportAndRestoresConfirmedSnapshot() throws IOException {
        Path snapshot = directory.resolve("exports/student.json");
        Path missing = directory.resolve("missing.json");

        RunResult result =
                runScript(
                        script(
                                "register",
                                "student",
                                "Study12345",
                                "login",
                                "student",
                                "Study12345",
                                "category-add",
                                "2",
                                "Еда",
                                "budget-set",
                                "1",
                                "1000",
                                "export",
                                snapshot.toString(),
                                "budget-set",
                                "1",
                                "2000",
                                "import",
                                snapshot.toString(),
                                "нет",
                                "budgets",
                                "import",
                                snapshot.toString(),
                                "да",
                                "import",
                                missing.toString(),
                                "да",
                                "budgets",
                                "exit"));

        Wallet wallet = result.walletFor("student");
        Category food = expenseCategory(wallet);

        assertAll(
                () -> assertTrue(Files.exists(snapshot)),
                () -> assertTrue(result.output().contains("Импорт отменён.")),
                () -> assertTrue(result.output().contains("2000.00")),
                () -> assertTrue(result.output().contains("Снимок кошелька импортирован.")),
                () -> assertTrue(result.output().contains("Ошибка чтения или записи:")),
                () ->
                        assertEquals(
                                new BigDecimal("1000.00"),
                                wallet.getBudget(food.getId()).orElseThrow()),
                () -> assertTrue(wallet.getTransactions().isEmpty()));
    }

    private RunResult runScript(String commands) throws IOException {
        InMemoryUserRepository users = new InMemoryUserRepository();

        JsonWalletStorage storage = new JsonWalletStorage(directory.resolve("wallets"));

        PersistentWalletRepository wallets = new PersistentWalletRepository(storage);

        StringWriter output = new StringWriter();

        ConsoleIO io = new ConsoleIO(new StringReader(commands), output);

        try (ApplicationService application =
                new ApplicationService(
                        users,
                        wallets,
                        new JsonUserStorage(directory.resolve("users.json")),
                        storage,
                        new Pbkdf2PasswordHasher())) {
            application.start();

            TransferService transfers =
                    new TransferService(users, new WalletService(users, wallets));

            ConsoleApplication console =
                    new ConsoleApplication(application, io, transfers, new JsonWalletExchange());

            console.run();
        }

        return new RunResult(output.toString(), users, wallets);
    }

    private String script(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private Category expenseCategory(Wallet wallet) {
        return wallet.getCategories().stream()
                .filter(category -> category.getType() == TransactionType.EXPENSE)
                .findFirst()
                .orElseThrow();
    }

    private record RunResult(String output, UserRepository users, WalletRepository wallets) {

        Wallet walletFor(String login) {
            return wallets.findByUserId(users.findByLogin(login).orElseThrow().getId())
                    .orElseThrow();
        }
    }
}
