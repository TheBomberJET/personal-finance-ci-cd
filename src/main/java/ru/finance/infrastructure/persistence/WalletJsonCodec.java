package ru.finance.infrastructure.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.Category;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.Wallet;

public final class WalletJsonCodec {

    private static final String FORMAT = "personal-finance-wallet-v1";

    private final Gson gson =
            new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();

    public String encode(Wallet wallet) {
        Objects.requireNonNull(wallet, "Не указан кошелёк");

        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("userId", wallet.getUserId().toString());

        JsonArray categories = new JsonArray();

        for (Category category : wallet.getCategories()) {
            JsonObject item = new JsonObject();
            item.addProperty("id", category.getId().toString());
            item.addProperty("name", category.getName());
            item.addProperty("type", category.getType().name());
            categories.add(item);
        }

        root.add("categories", categories);

        JsonArray transactions = new JsonArray();

        for (Transaction transaction : wallet.getTransactions()) {
            JsonObject item = new JsonObject();
            item.addProperty("id", transaction.getId().toString());
            item.addProperty("type", transaction.getType().name());
            item.addProperty("categoryId", transaction.getCategoryId().toString());
            item.addProperty("amount", transaction.getAmount().toPlainString());
            item.addProperty("date", transaction.getDate().toString());
            item.addProperty("description", transaction.getDescription());
            transactions.add(item);
        }

        root.add("transactions", transactions);

        JsonArray budgets = new JsonArray();

        wallet.getBudgets()
                .forEach(
                        (categoryId, limit) -> {
                            JsonObject item = new JsonObject();
                            item.addProperty("categoryId", categoryId.toString());
                            item.addProperty("limit", limit.toPlainString());
                            budgets.add(item);
                        });

        root.add("budgets", budgets);

        return gson.toJson(root);
    }

    public Wallet decode(String json, UUID expectedUserId) throws IOException {
        Objects.requireNonNull(expectedUserId, "Не указан владелец кошелька");

        try {
            JsonObject root = gson.fromJson(json, JsonObject.class);

            if (root == null) {
                throw new IllegalArgumentException("Файл кошелька пуст");
            }

            if (!FORMAT.equals(readString(root, "format"))) {
                throw new IllegalArgumentException("Неподдерживаемый формат кошелька");
            }

            UUID userId = UUID.fromString(readString(root, "userId"));

            if (!expectedUserId.equals(userId)) {
                throw new IllegalArgumentException("Кошелёк принадлежит другому пользователю");
            }

            Wallet wallet = new Wallet(userId);

            for (JsonElement element : readArray(root, "categories")) {
                JsonObject item = readObject(element);

                wallet.addCategory(
                        new Category(
                                UUID.fromString(readString(item, "id")),
                                readString(item, "name"),
                                TransactionType.valueOf(readString(item, "type"))));
            }

            for (JsonElement element : readArray(root, "transactions")) {
                JsonObject item = readObject(element);

                wallet.addTransaction(
                        new Transaction(
                                UUID.fromString(readString(item, "id")),
                                TransactionType.valueOf(readString(item, "type")),
                                UUID.fromString(readString(item, "categoryId")),
                                new BigDecimal(readString(item, "amount")),
                                LocalDate.parse(readString(item, "date")),
                                readString(item, "description")));
            }

            for (JsonElement element : readArray(root, "budgets")) {
                JsonObject item = readObject(element);
                UUID categoryId = UUID.fromString(readString(item, "categoryId"));

                if (wallet.getBudget(categoryId).isPresent()) {
                    throw new IllegalArgumentException("В файле повторяется бюджет категории");
                }

                wallet.setBudget(categoryId, new BigDecimal(readString(item, "limit")));
            }

            return wallet;
        } catch (RuntimeException exception) {
            throw new IOException(
                    "Некорректные данные кошелька: " + exception.getMessage(), exception);
        }
    }

    private String readString(JsonObject object, String name) {
        JsonElement value = object.get(name);

        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Поле «" + name + "» должно быть строкой");
        }

        return value.getAsString();
    }

    private JsonArray readArray(JsonObject object, String name) {
        JsonElement value = object.get(name);

        if (value == null || !value.isJsonArray()) {
            throw new IllegalArgumentException("Поле «" + name + "» должно быть массивом");
        }

        return value.getAsJsonArray();
    }

    private JsonObject readObject(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException("Элемент массива должен быть объектом");
        }

        return element.getAsJsonObject();
    }
}
