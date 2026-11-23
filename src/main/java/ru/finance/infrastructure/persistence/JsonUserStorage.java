package ru.finance.infrastructure.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import ru.finance.core.model.User;
import ru.finance.core.repository.UserStorage;

public final class JsonUserStorage implements UserStorage {

    private static final String FORMAT = "personal-finance-users-v1";

    private final Path file;

    private final Gson gson =
            new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();

    public JsonUserStorage(Path file) {
        this.file =
                Objects.requireNonNull(file, "Не указан файл пользователей")
                        .toAbsolutePath()
                        .normalize();
    }

    @Override
    public void save(List<User> users) throws IOException {
        List<User> snapshot = List.copyOf(users);
        validateUniqueUsers(snapshot);

        List<UserData> entries =
                snapshot.stream()
                        .map(
                                user ->
                                        new UserData(
                                                user.getId(),
                                                user.getLogin(),
                                                user.getPasswordHash()))
                        .toList();

        UserFile data = new UserFile(FORMAT, entries);

        AtomicFileWriter.write(file, gson.toJson(data));
    }

    @Override
    public List<User> load() throws IOException {
        if (Files.notExists(file)) {
            return List.of();
        }

        String json = Files.readString(file, StandardCharsets.UTF_8);

        try {
            UserFile data = gson.fromJson(json, UserFile.class);

            if (data == null) {
                throw new IllegalArgumentException("Файл пользователей пуст");
            }

            if (!FORMAT.equals(data.format())) {
                throw new IllegalArgumentException("Неподдерживаемый формат пользователей");
            }

            if (data.users() == null) {
                throw new IllegalArgumentException("В файле отсутствует список пользователей");
            }

            List<User> users =
                    data.users().stream()
                            .map(
                                    entry -> {
                                        Objects.requireNonNull(entry, "Пустая запись пользователя");

                                        return new User(
                                                entry.id(), entry.login(), entry.passwordHash());
                                    })
                            .toList();

            validateUniqueUsers(users);

            return users;
        } catch (RuntimeException exception) {
            throw new IOException(
                    "Некорректные данные пользователей: " + exception.getMessage(), exception);
        }
    }

    private void validateUniqueUsers(List<User> users) {
        Set<UUID> ids = new HashSet<>();
        Set<String> logins = new HashSet<>();

        for (User user : users) {
            if (!ids.add(user.getId())) {
                throw new IllegalArgumentException("Повторяется идентификатор пользователя");
            }

            if (!logins.add(user.getLogin())) {
                throw new IllegalArgumentException("Повторяется логин пользователя");
            }
        }
    }

    private record UserFile(String format, List<UserData> users) {}

    private record UserData(UUID id, String login, String passwordHash) {}
}
