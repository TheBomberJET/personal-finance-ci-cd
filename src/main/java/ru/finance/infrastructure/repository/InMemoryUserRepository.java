package ru.finance.infrastructure.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.User;
import ru.finance.core.repository.UserRepository;

public final class InMemoryUserRepository implements UserRepository {

    private final Map<UUID, User> usersById = new LinkedHashMap<>();
    private final Map<String, UUID> idsByLogin = new LinkedHashMap<>();

    @Override
    public void add(User user) {
        Objects.requireNonNull(user, "Не указан пользователь");

        if (usersById.containsKey(user.getId())) {
            throw new IllegalArgumentException(
                    "Пользователь с таким идентификатором уже существует");
        }

        if (idsByLogin.containsKey(user.getLogin())) {
            throw new IllegalArgumentException("Этот логин уже занят");
        }

        usersById.put(user.getId(), user);
        idsByLogin.put(user.getLogin(), user.getId());
    }

    @Override
    public Optional<User> findByLogin(String login) {
        String normalizedLogin = User.normalizeLogin(login);
        UUID id = idsByLogin.get(normalizedLogin);

        if (id == null) {
            return Optional.empty();
        }

        return Optional.of(usersById.get(id));
    }

    @Override
    public Optional<User> findById(UUID id) {
        Objects.requireNonNull(id, "Не указан идентификатор пользователя");

        return Optional.ofNullable(usersById.get(id));
    }

    @Override
    public List<User> findAll() {
        return List.copyOf(usersById.values());
    }
}
