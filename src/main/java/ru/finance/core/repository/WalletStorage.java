package ru.finance.core.repository;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.Wallet;

public interface WalletStorage {

    void save(Wallet wallet) throws IOException;

    Optional<Wallet> load(UUID userId) throws IOException;
}
