package ru.finance.infrastructure.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.WalletStorage;

public final class JsonWalletStorage implements WalletStorage {

    private final Path directory;
    private final WalletJsonCodec codec;

    public JsonWalletStorage(Path directory) {
        this.directory =
                Objects.requireNonNull(directory, "Не указана папка хранения кошельков")
                        .toAbsolutePath()
                        .normalize();

        this.codec = new WalletJsonCodec();
    }

    @Override
    public void save(Wallet wallet) throws IOException {
        Objects.requireNonNull(wallet, "Не указан кошелёк");

        AtomicFileWriter.write(walletPath(wallet.getUserId()), codec.encode(wallet));
    }

    @Override
    public Optional<Wallet> load(UUID userId) throws IOException {
        Path file = walletPath(userId);

        if (Files.notExists(file)) {
            return Optional.empty();
        }

        String json = Files.readString(file, StandardCharsets.UTF_8);

        return Optional.of(codec.decode(json, userId));
    }

    private Path walletPath(UUID userId) {
        Objects.requireNonNull(userId, "Не указан идентификатор пользователя");

        return directory.resolve(userId + ".json");
    }
}
