package ru.finance;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import ru.finance.cli.ConsoleApplication;
import ru.finance.cli.ConsoleIO;
import ru.finance.core.repository.UserRepository;
import ru.finance.core.repository.WalletRepository;
import ru.finance.core.repository.WalletStorage;
import ru.finance.core.service.ApplicationService;
import ru.finance.core.service.TransferService;
import ru.finance.core.service.WalletService;
import ru.finance.infrastructure.persistence.JsonUserStorage;
import ru.finance.infrastructure.persistence.JsonWalletExchange;
import ru.finance.infrastructure.persistence.JsonWalletStorage;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.repository.PersistentWalletRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

public final class Main {

    private Main() {}

    public static void main(String[] args) {
        ConsoleIO io =
                new ConsoleIO(
                        new InputStreamReader(System.in, StandardCharsets.UTF_8),
                        new OutputStreamWriter(System.out, StandardCharsets.UTF_8));

        UserRepository users = new InMemoryUserRepository();

        WalletStorage storage = new JsonWalletStorage(Path.of("data", "wallets"));

        WalletRepository wallets = new PersistentWalletRepository(storage);

        WalletService walletService = new WalletService(users, wallets);
        TransferService transfers = new TransferService(users, walletService);

        try (ApplicationService application =
                new ApplicationService(
                        users,
                        wallets,
                        new JsonUserStorage(Path.of("data", "users.json")),
                        storage,
                        new Pbkdf2PasswordHasher())) {
            application.start();

            ConsoleApplication console =
                    new ConsoleApplication(application, io, transfers, new JsonWalletExchange());

            console.run();
        } catch (UncheckedIOException exception) {
            io.println("Не удалось продолжить работу: " + exception.getCause().getMessage());
            System.exit(1);
        } catch (IOException exception) {
            io.println("Не удалось прочитать или сохранить данные: " + exception.getMessage());
            System.exit(1);
        }
    }
}
