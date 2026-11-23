package ru.finance.cli;

import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Objects;
import ru.finance.core.repository.WalletExchange;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.TransferService;

public final class ConsoleApplication {

    private final ApplicationService application;
    private final ConsoleIO io;

    private final AccountCommands accounts;
    private final FinanceCommands finances;
    private final ReportCommands reports;
    private final ExchangeCommands exchanges;

    public ConsoleApplication(
            ApplicationService application,
            ConsoleIO io,
            TransferService transfers,
            WalletExchange exchange) {
        this.application = Objects.requireNonNull(application, "Не указано приложение");
        this.io = Objects.requireNonNull(io, "Не указан консольный ввод");

        this.accounts = new AccountCommands(application, io);
        this.finances = new FinanceCommands(application, io);
        this.reports = new ReportCommands(application, io);
        this.exchanges = new ExchangeCommands(application, io, transfers, exchange);
    }

    public void run() throws IOException {
        io.println("Управление личными финансами");
        io.println("Введите help, чтобы посмотреть команды.");

        while (true) {
            try {
                String command = io.readLine(prompt()).strip().toLowerCase(Locale.ROOT);

                switch (command) {
                    case "" -> {}
                    case "help" -> help();
                    case "register" -> accounts.register();
                    case "login" -> accounts.login();
                    case "logout" -> accounts.logout();
                    case "save" -> accounts.save();

                    case "categories" -> finances.categories();
                    case "category-add" -> finances.addCategory();
                    case "category-rename" -> finances.renameCategory();

                    case "income" -> finances.addIncome();
                    case "expense" -> finances.addExpense();
                    case "history" -> finances.history();

                    case "budget-set" -> finances.setBudget();
                    case "budget-remove" -> finances.removeBudget();
                    case "budgets" -> finances.budgets();

                    case "stats" -> reports.statistics();
                    case "report" -> reports.saveReport();

                    case "transfer" -> exchanges.transfer();
                    case "export" -> exchanges.exportWallet();
                    case "import" -> exchanges.importWallet();

                    case "exit" -> {
                        application.close();
                        io.println("Данные сохранены. До свидания!");
                        return;
                    }

                    default -> io.println("Неизвестная команда. Введите help.");
                }
            } catch (EOFException exception) {
                application.close();
                io.println("Ввод завершён. Данные сохранены.");
                return;
            } catch (UncheckedIOException exception) {
                io.println("Ошибка загрузки: " + exception.getCause().getMessage());
            } catch (IOException exception) {
                io.println("Ошибка чтения или записи: " + exception.getMessage());
            } catch (IllegalArgumentException | IllegalStateException exception) {
                io.println("Ошибка: " + exception.getMessage());
            }
        }
    }

    private String prompt() {
        if (application.isAuthenticated()) {
            return "[" + application.getCurrentUser().getLogin() + "]> ";
        }

        return "> ";
    }

    private void help() {
        io.println(
                """
                Команды вводятся по одной. Затем следуйте подсказкам.

                Аккаунты:
                  register         Зарегистрировать пользователя
                  login            Войти в аккаунт
                  logout           Сохранить данные и выйти из аккаунта
                  save             Сохранить данные
                  exit             Сохранить данные и завершить приложение

                Категории:
                  categories       Показать категории
                  category-add     Создать категорию доходов или расходов
                  category-rename  Переименовать категорию

                Операции:
                  income           Добавить доход
                  expense          Добавить расход
                  history          Показать историю операций
                  transfer         Перевести деньги по логину получателя

                Бюджеты:
                  budget-set       Установить или изменить бюджет
                  budget-remove    Удалить бюджет категории
                  budgets          Показать бюджеты и оставшиеся лимиты

                Статистика и файлы:
                  stats            Статистика по категориям и датам
                  report           Сохранить текстовый отчёт
                  export           Экспортировать кошелёк в JSON
                  import           Восстановить кошелёк из JSON
                  help             Показать справку

                Начало работы:
                  register → login → category-add → income → stats

                Форматы:
                  Сумма: 1500.50 или 1500,50
                  Дата: ГГГГ-ММ-ДД, например 2026-01-15
                  Несколько категорий: номера через запятую, например 1,3
                  В запросе периода Enter снимает ограничение по дате.

                Для работы с финансами сначала войдите в аккаунт.
                """);
    }
}
