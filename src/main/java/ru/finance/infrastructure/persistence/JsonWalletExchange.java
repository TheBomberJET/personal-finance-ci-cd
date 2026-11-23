package ru.finance.infrastructure.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.WalletExchange;

public final class JsonWalletExchange implements WalletExchange {

    private final WalletJsonCodec codec = new WalletJsonCodec();

    @Override
    public void exportWallet(Wallet wallet, Path file) throws IOException {
        Objects.requireNonNull(wallet, "Не указан кошелёк");
        Objects.requireNonNull(file, "Не указан файл экспорта");

        AtomicFileWriter.write(file, codec.encode(wallet));
    }

    @Override
    public void importWallet(Wallet wallet, Path file) throws IOException {
        Objects.requireNonNull(wallet, "Не указан кошелёк");
        Objects.requireNonNull(file, "Не указан файл импорта");

        String json = Files.readString(file, StandardCharsets.UTF_8);

        Wallet snapshot = codec.decode(json, wallet.getUserId());

        wallet.restoreFrom(snapshot);
    }
}
