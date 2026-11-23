package ru.finance.cli;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import ru.finance.core.model.Category;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

public final class CategorySelector {

    private final ConsoleIO io;

    public CategorySelector(ConsoleIO io) {
        this.io = Objects.requireNonNull(io, "Не указан консольный ввод");
    }

    public Category selectAny(Wallet wallet) throws IOException {
        return selectFrom(wallet.getCategories());
    }

    public Category select(Wallet wallet, TransactionType type) throws IOException {
        List<Category> categories =
                wallet.getCategories().stream()
                        .filter(category -> category.getType() == type)
                        .toList();

        return selectFrom(categories);
    }

    public List<UUID> selectMultiple(Wallet wallet) throws IOException {
        List<Category> categories = wallet.getCategories();

        if (categories.isEmpty()) {
            io.println("Категорий пока нет. Выборка будет пустой.");
            return List.of();
        }

        showCategories(categories);

        String value =
                io.readLine("Номера категорий через запятую " + "(Enter — все категории): ")
                        .strip();

        if (value.isEmpty()) {
            return List.of();
        }

        Set<UUID> selected = new LinkedHashSet<>();

        for (String part : value.split(",", -1)) {
            int number;

            try {
                number = Integer.parseInt(part.strip());
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(
                        "Номера категорий должны быть целыми числами, " + "разделёнными запятыми",
                        exception);
            }

            selected.add(categoryAt(categories, number).getId());
        }

        return List.copyOf(selected);
    }

    private Category selectFrom(List<Category> categories) throws IOException {
        if (categories.isEmpty()) {
            throw new IllegalArgumentException(
                    "Нет подходящих категорий. "
                            + "Сначала создайте категорию командой category-add");
        }

        showCategories(categories);

        return categoryAt(categories, io.readInt("Номер категории: "));
    }

    private Category categoryAt(List<Category> categories, int number) {
        if (number < 1 || number > categories.size()) {
            throw new IllegalArgumentException("Категория с номером " + number + " не найдена");
        }

        return categories.get(number - 1);
    }

    private void showCategories(List<Category> categories) {
        for (int i = 0; i < categories.size(); i++) {
            Category category = categories.get(i);

            String type = category.getType() == TransactionType.INCOME ? "Доход" : "Расход";

            io.println((i + 1) + ". [" + type + "] " + category.getName());
        }
    }
}
