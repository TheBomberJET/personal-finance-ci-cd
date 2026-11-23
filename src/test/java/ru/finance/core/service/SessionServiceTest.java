package ru.finance.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.finance.core.model.Category;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.repository.InMemoryWalletRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

class SessionServiceTest {

    private InMemoryWalletRepository walletRepository;
    private SessionService sessionService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        InMemoryUserRepository userRepository = new InMemoryUserRepository();

        walletRepository = new InMemoryWalletRepository();

        AuthService authService = new AuthService(userRepository, new Pbkdf2PasswordHasher());

        WalletService walletService = new WalletService(userRepository, walletRepository);

        sessionService = new SessionService(authService, walletService);

        alice = authService.register("alice", "Alice123");
        bob = authService.register("bob", "BobSecret123");
    }

    @Test
    void deniesAccessBeforeLogin() {
        assertAll(
                () -> assertFalse(sessionService.isAuthenticated()),
                () ->
                        assertThrows(
                                IllegalStateException.class, () -> sessionService.getCurrentUser()),
                () ->
                        assertThrows(
                                IllegalStateException.class,
                                () -> sessionService.getCurrentWallet()));
    }

    @Test
    void successfulLoginSelectsUsersOwnWallet() {
        User loggedIn = sessionService.login("ALICE", "Alice123");

        assertAll(
                () -> assertTrue(sessionService.isAuthenticated()),
                () -> assertEquals(alice.getId(), loggedIn.getId()),
                () -> assertEquals(alice.getId(), sessionService.getCurrentUser().getId()),
                () -> assertEquals(alice.getId(), sessionService.getCurrentWallet().getUserId()),
                () -> assertEquals(1, walletRepository.findAll().size()));
    }

    @Test
    void failedLoginDoesNotCreateSessionOrWallet() {
        assertThrows(
                IllegalArgumentException.class, () -> sessionService.login("alice", "Wrong123"));

        assertAll(
                () -> assertFalse(sessionService.isAuthenticated()),
                () -> assertTrue(walletRepository.findAll().isEmpty()),
                () ->
                        assertThrows(
                                IllegalStateException.class,
                                () -> sessionService.getCurrentWallet()));
    }

    @Test
    void logoutRevokesAccessToCurrentUserAndWallet() {
        sessionService.login("alice", "Alice123");

        sessionService.logout();

        assertAll(
                () -> assertFalse(sessionService.isAuthenticated()),
                () ->
                        assertThrows(
                                IllegalStateException.class, () -> sessionService.getCurrentUser()),
                () ->
                        assertThrows(
                                IllegalStateException.class,
                                () -> sessionService.getCurrentWallet()));
    }

    @Test
    void switchingAccountsPreservesSeparateWallets() {
        sessionService.login("alice", "Alice123");
        Wallet aliceWallet = sessionService.getCurrentWallet();

        Category food = new Category(UUID.randomUUID(), "Еда", TransactionType.EXPENSE);
        aliceWallet.addCategory(food);

        aliceWallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.EXPENSE,
                        food.getId(),
                        new BigDecimal("100.00"),
                        LocalDate.of(2026, 1, 15),
                        ""));

        sessionService.logout();
        sessionService.login("bob", "BobSecret123");

        Wallet bobWallet = sessionService.getCurrentWallet();

        assertAll(
                () -> assertEquals(bob.getId(), bobWallet.getUserId()),
                () -> assertTrue(bobWallet.getTransactions().isEmpty()),
                () -> assertTrue(bobWallet.getCategories().isEmpty()),
                () -> assertEquals(new BigDecimal("0.00"), bobWallet.getBalance()));

        sessionService.logout();
        sessionService.login("alice", "Alice123");

        assertAll(
                () -> assertSame(aliceWallet, sessionService.getCurrentWallet()),
                () ->
                        assertEquals(
                                new BigDecimal("-100.00"),
                                sessionService.getCurrentWallet().getBalance()),
                () -> assertEquals(2, walletRepository.findAll().size()));
    }

    @Test
    void refusesAccountSwitchWithoutLogout() {
        sessionService.login("alice", "Alice123");

        assertThrows(
                IllegalStateException.class, () -> sessionService.login("bob", "BobSecret123"));

        assertAll(
                () -> assertEquals(alice.getId(), sessionService.getCurrentUser().getId()),
                () -> assertEquals(alice.getId(), sessionService.getCurrentWallet().getUserId()),
                () -> assertEquals(1, walletRepository.findAll().size()));
    }
}
