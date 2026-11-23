package ru.finance.cli;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.Notification;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.WalletExchange;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.NotificationService;
import ru.finance.core.service.TransferService;

public final class ExchangeCommands {

    private final ApplicationService application;
    private final ConsoleIO io;
    private final TransferService transfers;
    private final WalletExchange exchange;

    private final NotificationService notifications = new NotificationService();
    private final ReportFormatter formatter = new ReportFormatter();

    public ExchangeCommands(
            ApplicationService application,
            ConsoleIO io,
            TransferService transfers,
            WalletExchange exchange) {
        this.application = Objects.requireNonNull(application, "Не указано приложение");
        this.io = Objects.requireNonNull(io, "Не указан консольный ввод");
        this.transfers = Objects.requireNonNull(transfers, "Не указан сервис переводов");
        this.exchange = Objects.requireNonNull(exchange, "Не указан сервис импорта и экспорта");
    }

    public void transfer() throws IOException {
        User sender = application.getCurrentUser();
        Wallet wallet = application.getCurrentWallet();

        String recipient = io.readRequired("Логин получателя: ");
        BigDecimal amount = io.readMoney("Сумма перевода: ");

        LocalDate date = io.readDateOrToday("Дата ГГГГ-ММ-ДД (Enter — сегодня): ");

        String description = io.readLine("Описание (Enter — без описания): ");

        UUID transferId = transfers.transfer(sender.getId(), recipient, amount, date, description);

        io.println("Перевод выполнен. Идентификатор: " + transferId);
        showNotifications(wallet);
    }

    public void exportWallet() throws IOException {
        Wallet wallet = application.getCurrentWallet();

        Path file = Path.of(io.readRequired("Файл экспорта, например exports/wallet.json: "));

        exchange.exportWallet(wallet, file);

        io.println("Кошелёк экспортирован: " + file.toAbsolutePath().normalize());
    }

    public void importWallet() throws IOException {
        Wallet wallet = application.getCurrentWallet();

        Path file = Path.of(io.readRequired("Файл импорта: "));

        boolean confirmed =
                io.confirm(
                        "Импорт заменит все категории, операции и бюджеты "
                                + "текущего кошелька. Введите «да» для подтверждения: ");

        if (!confirmed) {
            io.println("Импорт отменён.");
            return;
        }

        exchange.importWallet(wallet, file);

        io.println("Снимок кошелька импортирован.");
        showNotifications(wallet);
    }

    private void showNotifications(Wallet wallet) {
        List<Notification> messages = notifications.check(wallet);

        if (!messages.isEmpty()) {
            io.println(formatter.formatNotifications(messages));
        }
    }
}
