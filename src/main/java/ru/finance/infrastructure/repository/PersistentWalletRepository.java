package ru.finance.infrastructure.repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.WalletRepository;
import ru.finance.core.repository.WalletStorage;

public final class PersistentWalletRepository implements WalletRepository {

    private final InMemoryWalletRepository memory = new InMemoryWalletRepository();

    private final WalletStorage storage;

    public PersistentWalletRepository(WalletStorage storage) {
        this.storage = Objects.requireNonNull(storage, "Не указано файловое хранилище кошельков");
    }

    @Override
    public void save(Wallet wallet) {
        memory.save(wallet);
    }

    @Override
    public Optional<Wallet> findByUserId(UUID userId) {
        Objects.requireNonNull(userId, "Не указан идентификатор пользователя");

        Optional<Wallet> cached = memory.findByUserId(userId);

        if (cached.isPresent()) {
            return cached;
        }

        try {
            Optional<Wallet> loaded = storage.load(userId);

            loaded.ifPresent(memory::save);

            return loaded;
        } catch (IOException exception) {
            throw new UncheckedIOException("Не удалось загрузить кошелёк пользователя", exception);
        }
    }

    @Override
    public List<Wallet> findAll() {
        return memory.findAll();
    }
}
