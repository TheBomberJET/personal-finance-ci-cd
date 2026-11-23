package ru.finance.cli;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import ru.finance.core.model.Notification;
import ru.finance.core.model.User;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.NotificationService;

public final class AccountCommands {

    private final ApplicationService application;
    private final ConsoleIO io;

    private final ReportFormatter formatter = new ReportFormatter();
    private final NotificationService notifications = new NotificationService();

    public AccountCommands(ApplicationService application, ConsoleIO io) {
        this.application = Objects.requireNonNull(application, "Не указано приложение");
        this.io = Objects.requireNonNull(io, "Не указан консольный ввод");
    }

    public void register() throws IOException {
        String login = io.readRequired("Логин нового пользователя: ");
        String password = io.readLine("Пароль: ");

        User user = application.register(login, password);

        io.println(
                "Пользователь "
                        + user.getLogin()
                        + " зарегистрирован. Для входа используйте login.");
    }

    public void login() throws IOException {
        if (application.isAuthenticated()) {
            throw new IllegalStateException("Сначала выйдите из текущего аккаунта командой logout");
        }

        String login = io.readRequired("Логин: ");
        String password = io.readLine("Пароль: ");

        User user = application.login(login, password);

        io.println("Выполнен вход: " + user.getLogin());

        List<Notification> messages = notifications.check(application.getCurrentWallet());

        if (!messages.isEmpty()) {
            io.println(formatter.formatNotifications(messages));
        }
    }

    public void logout() throws IOException {
        application.logout();
        io.println("Данные сохранены. Выполнен выход из аккаунта.");
    }

    public void save() throws IOException {
        application.save();
        io.println("Данные сохранены.");
    }
}
