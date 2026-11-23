package ru.finance.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class TransactionTest {

    private static final UUID CATEGORY_ID = UUID.randomUUID();
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);

    @ParameterizedTest
    @EnumSource(TransactionType.class)
    void createsIncomeAndExpense(TransactionType type) {
        UUID id = UUID.randomUUID();

        Transaction transaction =
                new Transaction(
                        id,
                        type,
                        CATEGORY_ID,
                        new BigDecimal("1500.50"),
                        DATE,
                        "Покупка или поступление");

        assertAll(
                () -> assertEquals(id, transaction.getId()),
                () -> assertEquals(type, transaction.getType()),
                () -> assertEquals(CATEGORY_ID, transaction.getCategoryId()),
                () -> assertEquals(new BigDecimal("1500.50"), transaction.getAmount()),
                () -> assertEquals(DATE, transaction.getDate()),
                () -> assertEquals("Покупка или поступление", transaction.getDescription()));
    }

    @Test
    void addsDecimalPlacesWithoutChangingAmount() {
        Transaction transaction = createTransaction(new BigDecimal("100"), "");

        assertEquals(new BigDecimal("100.00"), transaction.getAmount());
    }

    @Test
    void acceptsOneKopeck() {
        Transaction transaction = createTransaction(new BigDecimal("0.01"), "");

        assertEquals(new BigDecimal("0.01"), transaction.getAmount());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-10", "0.001", "100.999"})
    void rejectsInvalidAmount(String amount) {
        assertThrows(
                IllegalArgumentException.class,
                () -> createTransaction(new BigDecimal(amount), ""));
    }

    @Test
    void rejectsMissingAmount() {
        assertThrows(IllegalArgumentException.class, () -> createTransaction(null, ""));
    }

    @Test
    void rejectsMissingRequiredFields() {
        BigDecimal amount = new BigDecimal("100.00");

        assertAll(
                () ->
                        assertThrows(
                                NullPointerException.class,
                                () ->
                                        new Transaction(
                                                null,
                                                TransactionType.INCOME,
                                                CATEGORY_ID,
                                                amount,
                                                DATE,
                                                "")),
                () ->
                        assertThrows(
                                NullPointerException.class,
                                () ->
                                        new Transaction(
                                                UUID.randomUUID(),
                                                null,
                                                CATEGORY_ID,
                                                amount,
                                                DATE,
                                                "")),
                () ->
                        assertThrows(
                                NullPointerException.class,
                                () ->
                                        new Transaction(
                                                UUID.randomUUID(),
                                                TransactionType.INCOME,
                                                null,
                                                amount,
                                                DATE,
                                                "")),
                () ->
                        assertThrows(
                                NullPointerException.class,
                                () ->
                                        new Transaction(
                                                UUID.randomUUID(),
                                                TransactionType.INCOME,
                                                CATEGORY_ID,
                                                amount,
                                                null,
                                                "")));
    }

    @Test
    void removesSurroundingSpacesFromDescription() {
        Transaction transaction = createTransaction(new BigDecimal("100.00"), "  Продукты  ");

        assertEquals("Продукты", transaction.getDescription());
    }

    @Test
    void allowsMissingDescription() {
        Transaction transaction = createTransaction(new BigDecimal("100.00"), null);

        assertEquals("", transaction.getDescription());
    }

    private Transaction createTransaction(BigDecimal amount, String description) {
        return new Transaction(
                UUID.randomUUID(), TransactionType.EXPENSE, CATEGORY_ID, amount, DATE, description);
    }
}
