package ru.finance.core.service;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.UserRepository;
import ru.finance.core.repository.UserStorage;
import ru.finance.core.repository.WalletRepository;
import ru.finance.core.repository.WalletStorage;
import ru.finance.core.security.PasswordHasher;

public final class ApplicationService implements AutoCloseable {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final UserStorage userStorage;
    private final WalletStorage walletStorage;

    private final AuthService authService;
    private final SessionService sessionService;

    private boolean started;

    public ApplicationService(
            UserRepository userRepository,
            WalletRepository walletRepository,
            UserStorage userStorage,
            WalletStorage walletStorage,
            PasswordHasher passwordHasher) {
        this.userRepository =
                Objects.requireNonNull(userRepository, "Не указано хранилище пользователей");
        this.walletRepository =
                Objects.requireNonNull(walletRepository, "Не указано хранилище кошельков");
        this.userStorage =
                Objects.requireNonNull(userStorage, "Не указано файловое хранилище пользователей");
        this.walletStorage =
                Objects.requireNonNull(walletStorage, "Не указано файловое хранилище кошельков");

        this.authService = new AuthService(userRepository, passwordHasher);

        WalletService walletService = new WalletService(userRepository, walletRepository);

        this.sessionService = new SessionService(authService, walletService);
    }

    public void start() throws IOException {
        if (started) {
            throw new IllegalStateException("Приложение уже запущено");
        }

        if (!userRepository.findAll().isEmpty() || !walletRepository.findAll().isEmpty()) {
            throw new IllegalStateException("Для запуска нужны пустые хранилища в памяти");
        }

        List<User> users = userStorage.load();

        for (User user : users) {
            userRepository.add(user);
        }

        started = true;
    }

    public User register(String login, String password) {
        requireStarted();
        return authService.register(login, password);
    }

    public User login(String login, String password) {
        requireStarted();
        return sessionService.login(login, password);
    }

    public void logout() throws IOException {
        requireStarted();
        sessionService.getCurrentUser();

        save();
        sessionService.logout();
    }

    public void save() throws IOException {
        requireStarted();

        userStorage.save(userRepository.findAll());

        for (Wallet wallet : walletRepository.findAll()) {
            walletStorage.save(wallet);
        }
    }

    public boolean isAuthenticated() {
        return started && sessionService.isAuthenticated();
    }

    public User getCurrentUser() {
        requireStarted();
        return sessionService.getCurrentUser();
    }

    public Wallet getCurrentWallet() {
        requireStarted();
        return sessionService.getCurrentWallet();
    }

    @Override
    public void close() throws IOException {
        if (!started) {
            return;
        }

        save();
        sessionService.logout();
        started = false;
    }

    private void requireStarted() {
        if (!started) {
            throw new IllegalStateException("Приложение не запущено");
        }
    }
}
