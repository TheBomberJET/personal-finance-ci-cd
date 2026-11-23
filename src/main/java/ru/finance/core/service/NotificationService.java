package ru.finance.core.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import ru.finance.core.model.Category;
import ru.finance.core.model.Notification;
import ru.finance.core.model.NotificationType;
import ru.finance.core.model.Wallet;

public final class NotificationService {

    private static final BigDecimal WARNING_THRESHOLD = new BigDecimal("0.80");

    public List<Notification> check(Wallet wallet) {
        Objects.requireNonNull(wallet, "Не указан кошелёк");

        List<Notification> notifications = new ArrayList<>();

        for (Category category : wallet.getCategories()) {
            Optional<BigDecimal> budget = wallet.getBudget(category.getId());

            if (budget.isEmpty()) {
                continue;
            }

            BigDecimal limit = budget.orElseThrow();
            BigDecimal spent = wallet.getCategoryTotal(category.getId());

            if (spent.signum() == 0) {
                continue;
            }

            int comparison = spent.compareTo(limit);

            if (comparison > 0) {
                notifications.add(
                        new Notification(
                                NotificationType.BUDGET_EXCEEDED,
                                "Превышен бюджет категории «"
                                        + category.getName()
                                        + "» на "
                                        + spent.subtract(limit).toPlainString()
                                        + "."));
            } else if (comparison == 0) {
                notifications.add(
                        new Notification(
                                NotificationType.BUDGET_REACHED,
                                "Бюджет категории «"
                                        + category.getName()
                                        + "» полностью израсходован."));
            } else if (spent.compareTo(limit.multiply(WARNING_THRESHOLD)) >= 0) {
                notifications.add(
                        new Notification(
                                NotificationType.BUDGET_NEAR_LIMIT,
                                "Использовано не менее 80% бюджета категории «"
                                        + category.getName()
                                        + "». Осталось: "
                                        + limit.subtract(spent).toPlainString()
                                        + "."));
            }
        }

        BigDecimal income = wallet.getTotalIncome();
        BigDecimal expenses = wallet.getTotalExpenses();
        BigDecimal balance = income.subtract(expenses);

        if (expenses.compareTo(income) > 0) {
            notifications.add(
                    new Notification(
                            NotificationType.EXPENSES_EXCEED_INCOME,
                            "Расходы превысили доходы на "
                                    + expenses.subtract(income).toPlainString()
                                    + ". Баланс: "
                                    + balance.toPlainString()
                                    + "."));
        }

        if (balance.signum() == 0 && !wallet.getTransactions().isEmpty()) {
            notifications.add(
                    new Notification(NotificationType.ZERO_BALANCE, "Баланс кошелька равен нулю."));
        }

        return List.copyOf(notifications);
    }
}
