package ru.finance.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.finance.core.model.Category;
import ru.finance.core.model.Notification;
import ru.finance.core.model.NotificationType;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

class NotificationServiceTest {

    private final NotificationService service = new NotificationService();

    private Wallet wallet;
    private Category food;

    @BeforeEach
    void setUp() {
        wallet = new Wallet(UUID.randomUUID());

        Category salary = addCategory("Зарплата", TransactionType.INCOME);
        food = addCategory("Еда", TransactionType.EXPENSE);

        addTransaction(salary, "1000");
    }

    @Test
    void doesNotNotifyForNewEmptyWallet() {
        Wallet emptyWallet = new Wallet(UUID.randomUUID());

        assertTrue(service.check(emptyWallet).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "79.99"})
    void doesNotWarnBelowEightyPercent(String spent) {
        wallet.setBudget(food.getId(), new BigDecimal("100"));

        if (new BigDecimal(spent).signum() > 0) {
            addTransaction(food, spent);
        }

        assertTrue(service.check(wallet).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"80", "99.99"})
    void warnsFromEightyPercentUntilFullLimit(String spent) {
        wallet.setBudget(food.getId(), new BigDecimal("100"));
        addTransaction(food, spent);

        assertNotificationTypes(service.check(wallet), NotificationType.BUDGET_NEAR_LIMIT);
    }

    @Test
    void notifiesWhenBudgetIsExactlySpent() {
        wallet.setBudget(food.getId(), new BigDecimal("100"));
        addTransaction(food, "100");

        assertNotificationTypes(service.check(wallet), NotificationType.BUDGET_REACHED);
    }

    @Test
    void reportsCategoryAndOverspendingAmount() {
        wallet.setBudget(food.getId(), new BigDecimal("100"));
        addTransaction(food, "125.50");

        List<Notification> notifications = service.check(wallet);

        assertNotificationTypes(notifications, NotificationType.BUDGET_EXCEEDED);

        assertAll(
                () -> assertTrue(notifications.get(0).message().contains("Еда")),
                () -> assertTrue(notifications.get(0).message().contains("25.50")));
    }

    @Test
    void zeroBudgetWarnsOnlyAfterExpenseIsAdded() {
        wallet.setBudget(food.getId(), new BigDecimal("0"));

        assertTrue(service.check(wallet).isEmpty());

        addTransaction(food, "0.01");

        assertNotificationTypes(service.check(wallet), NotificationType.BUDGET_EXCEEDED);
    }

    @Test
    void doesNotProduceBudgetWarningWithoutBudget() {
        addTransaction(food, "900");

        assertTrue(service.check(wallet).isEmpty());
    }

    @Test
    void warnsWhenExpensesExceedIncome() {
        addTransaction(food, "1000.01");

        List<Notification> notifications = service.check(wallet);

        assertNotificationTypes(notifications, NotificationType.EXPENSES_EXCEED_INCOME);

        assertTrue(notifications.get(0).message().contains("0.01"));
    }

    @Test
    void notifiesAboutZeroBalanceAfterTransactions() {
        addTransaction(food, "1000");

        assertNotificationTypes(service.check(wallet), NotificationType.ZERO_BALANCE);
    }

    @Test
    void recalculatesWarningsAfterBudgetChanges() {
        wallet.setBudget(food.getId(), new BigDecimal("100"));
        addTransaction(food, "80");

        assertNotificationTypes(service.check(wallet), NotificationType.BUDGET_NEAR_LIMIT);

        wallet.setBudget(food.getId(), new BigDecimal("200"));

        assertTrue(service.check(wallet).isEmpty());

        wallet.setBudget(food.getId(), new BigDecimal("50"));

        assertNotificationTypes(service.check(wallet), NotificationType.BUDGET_EXCEEDED);
    }

    @Test
    void checksEachCategoryIndependently() {
        Category taxi = addCategory("Такси", TransactionType.EXPENSE);

        wallet.setBudget(food.getId(), new BigDecimal("100"));
        wallet.setBudget(taxi.getId(), new BigDecimal("50"));

        addTransaction(food, "80");
        addTransaction(taxi, "50");

        List<Notification> notifications = service.check(wallet);

        assertNotificationTypes(
                notifications, NotificationType.BUDGET_NEAR_LIMIT, NotificationType.BUDGET_REACHED);

        assertAll(
                () -> assertTrue(notifications.get(0).message().contains("Еда")),
                () -> assertTrue(notifications.get(1).message().contains("Такси")));
    }

    @Test
    void reportsBudgetAndBalanceProblemsTogether() {
        wallet.setBudget(food.getId(), new BigDecimal("100"));
        addTransaction(food, "1200");

        assertNotificationTypes(
                service.check(wallet),
                NotificationType.BUDGET_EXCEEDED,
                NotificationType.EXPENSES_EXCEED_INCOME);
    }

    private void assertNotificationTypes(
            List<Notification> notifications, NotificationType... expectedTypes) {
        List<NotificationType> actualTypes =
                notifications.stream().map(Notification::type).toList();

        assertEquals(List.of(expectedTypes), actualTypes);
    }

    private Category addCategory(String name, TransactionType type) {
        Category category = new Category(UUID.randomUUID(), name, type);
        wallet.addCategory(category);
        return category;
    }

    private void addTransaction(Category category, String amount) {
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
