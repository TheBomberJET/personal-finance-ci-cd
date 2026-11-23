package ru.finance.core.service;

import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.UserRepository;
import ru.finance.core.repository.WalletRepository;

public final class WalletService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;

    public WalletService(UserRepository userRepository, WalletRepository walletRepository) {
        this.userRepository =
                Objects.requireNonNull(userRepository, "Не указано хранилище пользователей");
        this.walletRepository =
                Objects.requireNonNull(walletRepository, "Не указано хранилище кошельков");
    }

    public Wallet getOrCreateWallet(UUID userId) {
        Objects.requireNonNull(userId, "Не указан идентификатор пользователя");

        if (userRepository.findById(userId).isEmpty()) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        return walletRepository.findByUserId(userId).orElseGet(() -> createWallet(userId));
    }

    private Wallet createWallet(UUID userId) {
        Wallet wallet = new Wallet(userId);
        walletRepository.save(wallet);
        return wallet;
    }
}
