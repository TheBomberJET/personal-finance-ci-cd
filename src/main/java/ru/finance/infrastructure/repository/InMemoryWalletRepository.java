package ru.finance.infrastructure.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.WalletRepository;

public final class InMemoryWalletRepository implements WalletRepository {

    private final Map<UUID, Wallet> walletsByUserId = new LinkedHashMap<>();

    @Override
    public void save(Wallet wallet) {
        Objects.requireNonNull(wallet, "Не указан кошелёк");

        walletsByUserId.put(wallet.getUserId(), wallet);
    }

    @Override
    public Optional<Wallet> findByUserId(UUID userId) {
        Objects.requireNonNull(userId, "Не указан идентификатор пользователя");

        return Optional.ofNullable(walletsByUserId.get(userId));
    }

    @Override
    public List<Wallet> findAll() {
        return List.copyOf(walletsByUserId.values());
    }
}
