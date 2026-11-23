package ru.finance.cli;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.Category;
import ru.finance.core.model.Notification;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.NotificationService;

public final class FinanceCommands {

    private final ApplicationService application;
    private final ConsoleIO io;
    private final CategorySelector selector;

    private final ReportFormatter formatter = new ReportFormatter();
    private final NotificationService notifications = new NotificationService();

    public FinanceCommands(ApplicationService application, ConsoleIO io) {
        this.application = Objects.requireNonNull(application, "Не указано приложение");
        this.io = Objects.requireNonNull(io, "Не указан консольный ввод");
        this.selector = new CategorySelector(io);
    }

    public void categories() {
        io.println(formatter.formatCategories(application.getCurrentWallet()));
    }

    public void addCategory() throws IOException {
        Wallet wallet = application.getCurrentWallet();

        io.println("Тип категории: 1 — доход, 2 — расход.");

        TransactionType type =
                switch (io.readInt("Тип: ")) {
                    case 1 -> TransactionType.INCOME;
                    case 2 -> TransactionType.EXPENSE;
                    default ->
                            throw new IllegalArgumentException(
                                    "Выберите 1 для дохода или 2 для расхода");
                };

        String name = io.readRequired("Название категории: ");

        wallet.addCategory(new Category(UUID.randomUUID(), name, type));

        io.println("Категория создана.");
    }

    public void renameCategory() throws IOException {
        Wallet wallet = application.getCurrentWallet();
        Category category = selector.selectAny(wallet);

        String newName = io.readRequired("Новое название: ");

        wallet.renameCategory(category.getId(), newName);

        io.println("Категория переименована.");
    }

    public void addIncome() throws IOException {
        addTransaction(TransactionType.INCOME);
    }

    public void addExpense() throws IOException {
        addTransaction(TransactionType.EXPENSE);
    }

    public void setBudget() throws IOException {
        Wallet wallet = application.getCurrentWallet();

        Category category = selector.select(wallet, TransactionType.EXPENSE);

        BigDecimal limit = io.readMoney("Лимит бюджета: ");

        wallet.setBudget(category.getId(), limit);

        io.println("Бюджет установлен.");
        showNotifications(wallet);
    }

    public void removeBudget() throws IOException {
        Wallet wallet = application.getCurrentWallet();

        Category category = selector.select(wallet, TransactionType.EXPENSE);

        wallet.removeBudget(category.getId());

        io.println("Бюджет категории удалён.");
    }

    public void budgets() {
        io.println(formatter.formatBudgets(application.getCurrentWallet()));
    }

    public void history() {
        io.println(formatter.formatHistory(application.getCurrentWallet()));
    }

    private void addTransaction(TransactionType type) throws IOException {
        Wallet wallet = application.getCurrentWallet();
        Category category = selector.select(wallet, type);

        BigDecimal amount = io.readMoney("Сумма: ");

        LocalDate date = io.readDateOrToday("Дата ГГГГ-ММ-ДД (Enter — сегодня): ");

        String description = io.readLine("Описание (Enter — без описания): ");

        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(), type, category.getId(), amount, date, description));

        io.println(type == TransactionType.INCOME ? "Доход добавлен." : "Расход добавлен.");

        showNotifications(wallet);
    }

    private void showNotifications(Wallet wallet) {
        List<Notification> messages = notifications.check(wallet);

        if (!messages.isEmpty()) {
            io.println(formatter.formatNotifications(messages));
        }
    }
}
