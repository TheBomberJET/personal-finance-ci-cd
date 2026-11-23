package ru.finance.cli;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.StatisticsSummary;
import ru.finance.core.model.Wallet;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.NotificationService;
import ru.finance.core.service.StatisticsService;
import ru.finance.infrastructure.persistence.TextReportWriter;

public final class ReportCommands {

    private final ApplicationService application;
    private final ConsoleIO io;
    private final CategorySelector selector;

    private final StatisticsService statistics = new StatisticsService();
    private final NotificationService notifications = new NotificationService();
    private final ReportFormatter formatter = new ReportFormatter();
    private final TextReportWriter reportWriter = new TextReportWriter();

    public ReportCommands(ApplicationService application, ConsoleIO io) {
        this.application = Objects.requireNonNull(application, "Не указано приложение");
        this.io = Objects.requireNonNull(io, "Не указан консольный ввод");
        this.selector = new CategorySelector(io);
    }

    public void statistics() throws IOException {
        Wallet wallet = application.getCurrentWallet();
        io.println(buildReport(wallet));
    }

    public void saveReport() throws IOException {
        Wallet wallet = application.getCurrentWallet();
        String report = buildReport(wallet);

        Path file = Path.of(io.readRequired("Файл отчёта, например reports/report.txt: "));

        reportWriter.write(file, report);

        io.println("Отчёт сохранён: " + file.toAbsolutePath().normalize());
    }

    private String buildReport(Wallet wallet) throws IOException {
        List<UUID> categories = selector.selectMultiple(wallet);

        LocalDate from =
                io.readOptionalDate("Начало периода ГГГГ-ММ-ДД " + "(Enter — без ограничения): ");

        LocalDate to =
                io.readOptionalDate("Конец периода ГГГГ-ММ-ДД " + "(Enter — без ограничения): ");

        StatisticsSummary summary = statistics.summarize(wallet, categories, from, to);

        String period =
                "Период выборки: "
                        + (from == null ? "без начальной даты" : from.toString())
                        + " — "
                        + (to == null ? "без конечной даты" : to.toString());

        return period
                + "\n\n"
                + formatter.formatStatistics(wallet, summary)
                + "\n"
                + formatter.formatBudgets(wallet)
                + "\n"
                + formatter.formatNotifications(notifications.check(wallet));
    }
}
