package ru.finance.core.service;

import java.util.Objects;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;

public final class SessionService {

    private final AuthService authService;
    private final WalletService walletService;

    private Session currentSession;

    public SessionService(AuthService authService, WalletService walletService) {
        this.authService = Objects.requireNonNull(authService, "Не указан сервис авторизации");
        this.walletService = Objects.requireNonNull(walletService, "Не указан сервис кошельков");
    }

    public User login(String login, String password) {
        if (isAuthenticated()) {
            throw new IllegalStateException("Сначала выйдите из текущего аккаунта");
        }

        User user = authService.authenticate(login, password);
        Wallet wallet = walletService.getOrCreateWallet(user.getId());

        currentSession = new Session(user, wallet);

        return user;
    }

    public void logout() {
        currentSession = null;
    }

    public boolean isAuthenticated() {
        return currentSession != null;
    }

    public User getCurrentUser() {
        return requireSession().user();
    }

    public Wallet getCurrentWallet() {
        return requireSession().wallet();
    }

    private Session requireSession() {
        if (currentSession == null) {
            throw new IllegalStateException("Сначала войдите в аккаунт");
        }

        return currentSession;
    }

    private record Session(User user, Wallet wallet) {}
}
