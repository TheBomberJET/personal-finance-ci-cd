package ru.finance.core.repository;

import java.io.IOException;
import java.nio.file.Path;
import ru.finance.core.model.Wallet;

public interface WalletExchange {

    void exportWallet(Wallet wallet, Path file) throws IOException;

    void importWallet(Wallet wallet, Path file) throws IOException;
}
