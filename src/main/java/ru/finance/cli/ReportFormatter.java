package ru.finance.cli;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import ru.finance.core.model.Category;
import ru.finance.core.model.Notification;
import ru.finance.core.model.StatisticsSummary;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

public final class ReportFormatter {

    public String formatCategories(Wallet wallet) {
        StringBuilder result = new StringBuilder("Категории:\n");
        List<Category> categories = wallet.getCategories();

        if (categories.isEmpty()) {
            return result.append("Категорий пока нет.\n").toString();
        }

        for (int i = 0; i < categories.size(); i++) {
            Category category = categories.get(i);

            result.append(
                    String.format(
                            Locale.ROOT,
                            "%d. [%s] %s%n",
                            i + 1,
                            typeName(category.getType()),
                            category.getName()));
        }

        return result.toString();
    }

    public String formatStatistics(Wallet wallet, StatisticsSummary summary) {
        StringBuilder result = new StringBuilder();

        result.append("Баланс кошелька за всё время: ")
                .append(money(wallet.getBalance()))
                .append('\n');

        result.append("Доходы по выборке: ").append(money(summary.totalIncome())).append('\n');

        result.append("Расходы по выборке: ").append(money(summary.totalExpenses())).append('\n');

        result.append("Разница доходов и расходов по выборке: ")
                .append(money(summary.getBalance()))
                .append('\n');

        result.append("Количество операций: ").append(summary.transactionCount()).append('\n');

        if (!summary.hasTransactions()) {
            result.append("По выбранным условиям операций нет.\n");
        }

        result.append("\nСуммы по категориям:\n");

        for (Category category : wallet.getCategories()) {
            BigDecimal total = summary.totalsByCategory().get(category.getId());

            if (total != null) {
                result.append(
                        String.format(
                                Locale.ROOT,
                                "[%s] %s: %s%n",
                                typeName(category.getType()),
                                category.getName(),
                                money(total)));
            }
        }

        return result.toString();
    }

    public String formatBudgets(Wallet wallet) {
        StringBuilder result = new StringBuilder("Бюджеты по категориям за всё время:\n");

        int width = categoryWidth(wallet);
        String rowFormat = "%-" + width + "s %14s %14s %14s%n";

        result.append(
                String.format(Locale.ROOT, rowFormat, "Категория", "Лимит", "Расходы", "Остаток"));

        boolean hasExpenseCategories = false;

        for (Category category : wallet.getCategories()) {
            if (category.getType() != TransactionType.EXPENSE) {
                continue;
            }

            hasExpenseCategories = true;

            Optional<BigDecimal> budget = wallet.getBudget(category.getId());
            Optional<BigDecimal> remaining = wallet.getRemainingBudget(category.getId());

            result.append(
                    String.format(
                            Locale.ROOT,
                            rowFormat,
                            category.getName(),
                            budget.map(this::money).orElse("не задан"),
                            money(wallet.getCategoryTotal(category.getId())),
                            remaining.map(this::money).orElse("—")));
        }

        if (!hasExpenseCategories) {
            result.append("Категорий расходов пока нет.\n");
        }

        return result.toString();
    }

    public String formatHistory(Wallet wallet) {
        StringBuilder result = new StringBuilder("История операций:\n");

        if (wallet.getTransactions().isEmpty()) {
            return result.append("Операций пока нет.\n").toString();
        }

        String rowFormat = "%-10s %-7s %-" + categoryWidth(wallet) + "s %14s %s%n";

        result.append(
                String.format(
                        Locale.ROOT, rowFormat, "Дата", "Тип", "Категория", "Сумма", "Описание"));

        for (Transaction transaction : wallet.getTransactions()) {
            Category category = wallet.getCategory(transaction.getCategoryId());

            result.append(
                    String.format(
                            Locale.ROOT,
                            rowFormat,
                            transaction.getDate(),
                            typeName(transaction.getType()),
                            category.getName(),
                            money(transaction.getAmount()),
                            transaction.getDescription().replace('\n', ' ').replace('\r', ' ')));
        }

        return result.toString();
    }

    public String formatNotifications(List<Notification> notifications) {
        if (notifications.isEmpty()) {
            return "Оповещений нет.";
        }

        StringBuilder result = new StringBuilder("Оповещения:\n");

        for (Notification notification : notifications) {
            result.append("- ").append(notification.message()).append('\n');
        }

        return result.toString();
    }

    private String typeName(TransactionType type) {
        return type == TransactionType.INCOME ? "Доход" : "Расход";
    }

    private String money(BigDecimal value) {
        return value.setScale(2).toPlainString();
    }

    private int categoryWidth(Wallet wallet) {
        return Math.max(
                20,
                wallet.getCategories().stream()
                        .mapToInt(category -> category.getName().length())
                        .max()
                        .orElse(20));
    }
}
