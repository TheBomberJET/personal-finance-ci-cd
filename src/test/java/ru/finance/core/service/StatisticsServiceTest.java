package ru.finance.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.finance.core.model.Category;
import ru.finance.core.model.StatisticsSummary;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

class StatisticsServiceTest {

    private final StatisticsService service = new StatisticsService();

    private Wallet wallet;
    private Category food;
    private Category taxi;
    private Category salary;

    @BeforeEach
    void setUp() {
        wallet = new Wallet(UUID.randomUUID());

        food = addCategory("Еда", TransactionType.EXPENSE);
        taxi = addCategory("Такси", TransactionType.EXPENSE);
        salary = addCategory("Зарплата", TransactionType.INCOME);

        addTransaction(salary, "10000", "2026-01-01");
        addTransaction(food, "100", "2026-01-10");
        addTransaction(food, "200", "2026-01-20");
        addTransaction(taxi, "500", "2026-02-01");
        addTransaction(salary, "2000", "2026-02-05");
    }

    @Test
    void returnsZeroSummaryForEmptyWallet() {
        StatisticsSummary summary = service.summarize(new Wallet(UUID.randomUUID()));

        assertSummary(summary, "0.00", "0.00", 0);
        assertFalse(summary.hasTransactions());
        assertTrue(summary.totalsByCategory().isEmpty());
    }

    @Test
    void summarizesAllTransactionsWithoutFilters() {
        StatisticsSummary summary = service.summarize(wallet);

        assertSummary(summary, "12000.00", "800.00", 5);

        assertAll(
                () -> assertEquals(new BigDecimal("11200.00"), summary.getBalance()),
                () ->
                        assertEquals(
                                new BigDecimal("300.00"),
                                summary.totalsByCategory().get(food.getId())),
                () ->
                        assertEquals(
                                new BigDecimal("500.00"),
                                summary.totalsByCategory().get(taxi.getId())),
                () ->
                        assertEquals(
                                new BigDecimal("12000.00"),
                                summary.totalsByCategory().get(salary.getId())),
                () -> assertTrue(summary.hasTransactions()));
    }

    @Test
    void selectsMultipleCategoriesWithoutCountingDuplicates() {
        StatisticsSummary summary =
                service.summarize(
                        wallet, List.of(food.getId(), taxi.getId(), food.getId()), null, null);

        assertSummary(summary, "0.00", "800.00", 3);
        assertEquals(2, summary.totalsByCategory().size());
        assertFalse(summary.totalsByCategory().containsKey(salary.getId()));
    }

    @Test
    void includesBothDateBoundaries() {
        StatisticsSummary summary =
                service.summarize(
                        wallet, List.of(), LocalDate.of(2026, 1, 10), LocalDate.of(2026, 2, 1));

        assertSummary(summary, "0.00", "800.00", 3);
    }

    @Test
    void selectsTransactionsForSingleDay() {
        LocalDate day = LocalDate.of(2026, 1, 20);

        StatisticsSummary summary = service.summarize(wallet, List.of(), day, day);

        assertSummary(summary, "0.00", "200.00", 1);
    }

    @Test
    void supportsPeriodWithOnlyStartDate() {
        StatisticsSummary summary =
                service.summarize(wallet, List.of(), LocalDate.of(2026, 2, 1), null);

        assertSummary(summary, "2000.00", "500.00", 2);
    }

    @Test
    void supportsPeriodWithOnlyEndDate() {
        StatisticsSummary summary =
                service.summarize(wallet, List.of(), null, LocalDate.of(2026, 1, 10));

        assertSummary(summary, "10000.00", "100.00", 2);
    }

    @Test
    void combinesCategoryAndDateFilters() {
        StatisticsSummary summary =
                service.summarize(
                        wallet,
                        List.of(food.getId(), salary.getId()),
                        LocalDate.of(2026, 1, 10),
                        LocalDate.of(2026, 1, 31));

        assertSummary(summary, "0.00", "300.00", 2);

        assertAll(
                () ->
                        assertEquals(
                                new BigDecimal("300.00"),
                                summary.totalsByCategory().get(food.getId())),
                () ->
                        assertEquals(
                                new BigDecimal("0.00"),
                                summary.totalsByCategory().get(salary.getId())),
                () -> assertFalse(summary.totalsByCategory().containsKey(taxi.getId())));
    }

    @Test
    void rejectsUnknownCategoryEvenWhenPeriodHasNoTransactions() {
        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                service.summarize(
                                        wallet,
                                        List.of(UUID.randomUUID()),
                                        LocalDate.of(2030, 1, 1),
                                        LocalDate.of(2030, 1, 31)));

        assertTrue(exception.getMessage().contains("Категория не найдена"));
    }

    @Test
    void rejectsReversedDateRange() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.summarize(
                                wallet,
                                List.of(),
                                LocalDate.of(2026, 2, 1),
                                LocalDate.of(2026, 1, 1)));
    }

    @Test
    void reportsNoTransactionsForPeriodWithoutMatches() {
        StatisticsSummary summary =
                service.summarize(
                        wallet,
                        List.of(food.getId()),
                        LocalDate.of(2026, 3, 1),
                        LocalDate.of(2026, 3, 31));

        assertSummary(summary, "0.00", "0.00", 0);
        assertFalse(summary.hasTransactions());
        assertEquals(new BigDecimal("0.00"), summary.totalsByCategory().get(food.getId()));
    }

    @Test
    void summaryCannotBeModifiedAndDoesNotChangeWithWallet() {
        StatisticsSummary summary = service.summarize(wallet);

        assertThrows(UnsupportedOperationException.class, () -> summary.totalsByCategory().clear());

        addTransaction(food, "50", "2026-02-10");

        assertSummary(summary, "12000.00", "800.00", 5);
        assertEquals(new BigDecimal("300.00"), summary.totalsByCategory().get(food.getId()));
        assertEquals(new BigDecimal("850.00"), wallet.getTotalExpenses());
    }

    private void assertSummary(
            StatisticsSummary summary, String income, String expenses, int count) {
        assertAll(
                () -> assertEquals(new BigDecimal(income), summary.totalIncome()),
                () -> assertEquals(new BigDecimal(expenses), summary.totalExpenses()),
                () -> assertEquals(count, summary.transactionCount()));
    }

    private Category addCategory(String name, TransactionType type) {
        Category category = new Category(UUID.randomUUID(), name, type);
        wallet.addCategory(category);
        return category;
    }

    private void addTransaction(Category category, String amount, String date) {
        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        category.getType(),
                        category.getId(),
                        new BigDecimal(amount),
                        LocalDate.parse(date),
                        ""));
    }
}
