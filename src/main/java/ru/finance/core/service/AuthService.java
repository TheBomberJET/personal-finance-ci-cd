package ru.finance.core.service;

import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.User;
import ru.finance.core.repository.UserRepository;
import ru.finance.core.security.PasswordHasher;

public final class AuthService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;

    public AuthService(UserRepository userRepository, PasswordHasher passwordHasher) {
        this.userRepository =
                Objects.requireNonNull(userRepository, "Не указано хранилище пользователей");
        this.passwordHasher =
                Objects.requireNonNull(passwordHasher, "Не указан сервис хеширования паролей");
    }

    public User register(String login, String password) {
        String normalizedLogin = User.normalizeLogin(login);

        if (userRepository.findByLogin(normalizedLogin).isPresent()) {
            throw new IllegalArgumentException("Этот логин уже занят");
        }

        String passwordHash = passwordHasher.hash(password);

        User user = new User(UUID.randomUUID(), normalizedLogin, passwordHash);

        userRepository.add(user);

        return user;
    }

    public User authenticate(String login, String password) {
        String normalizedLogin = User.normalizeLogin(login);

        User user =
                userRepository
                        .findByLogin(normalizedLogin)
                        .orElseThrow(
                                () -> new IllegalArgumentException("Неверный логин или пароль"));

        if (!passwordHasher.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Неверный логин или пароль");
        }

        return user;
    }
}
