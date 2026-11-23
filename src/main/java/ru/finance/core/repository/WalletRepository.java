package ru.finance.core.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.Wallet;

public interface WalletRepository {

    void save(Wallet wallet);

    Optional<Wallet> findByUserId(UUID userId);

    List<Wallet> findAll();
}
