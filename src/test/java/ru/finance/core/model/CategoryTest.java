package ru.finance.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CategoryTest {

    @ParameterizedTest
    @EnumSource(TransactionType.class)
    void createsCategoryForEachTransactionType(TransactionType type) {
        UUID id = UUID.randomUUID();

        Category category = new Category(id, "Категория", type);

        assertAll(
                () -> assertEquals(id, category.getId()),
                () -> assertEquals("Категория", category.getName()),
                () -> assertEquals(type, category.getType()));
    }

    @Test
    void removesSurroundingSpacesFromName() {
        Category category =
                new Category(UUID.randomUUID(), "  Коммунальные услуги  ", TransactionType.EXPENSE);

        assertEquals("Коммунальные услуги", category.getName());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t\n"})
    void rejectsBlankName(String name) {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Category(UUID.randomUUID(), name, TransactionType.EXPENSE));
    }

    @Test
    void rejectsMissingId() {
        assertThrows(
                NullPointerException.class,
                () -> new Category(null, "Еда", TransactionType.EXPENSE));
    }

    @Test
    void rejectsMissingType() {
        assertThrows(
                NullPointerException.class, () -> new Category(UUID.randomUUID(), "Еда", null));
    }

    @Test
    void renamesCategoryWithoutChangingIdentityOrOriginal() {
        UUID id = UUID.randomUUID();
        Category original = new Category(id, "Еда", TransactionType.EXPENSE);

        Category renamed = original.withName("Продукты");

        assertAll(
                () -> assertEquals(id, renamed.getId()),
                () -> assertEquals("Продукты", renamed.getName()),
                () -> assertEquals(TransactionType.EXPENSE, renamed.getType()),
                () -> assertEquals("Еда", original.getName()));
    }

    @Test
    void rejectsBlankNameWhenRenaming() {
        Category category = new Category(UUID.randomUUID(), "Еда", TransactionType.EXPENSE);

        assertThrows(IllegalArgumentException.class, () -> category.withName(" "));

        assertEquals("Еда", category.getName());
    }
}
