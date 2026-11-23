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

class WalletServiceTest {

    private final InMemoryUserRepository userRepository = new InMemoryUserRepository();

    private final InMemoryWalletRepository walletRepository = new InMemoryWalletRepository();

    private final WalletService service = new WalletService(userRepository, walletRepository);

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = new User(UUID.randomUUID(), "alice", "test-hash-alice");
        bob = new User(UUID.randomUUID(), "bob", "test-hash-bob");

        userRepository.add(alice);
        userRepository.add(bob);
    }

    @Test
    void createsEmptyWalletBoundToRequestedUser() {
        Wallet wallet = service.getOrCreateWallet(alice.getId());

        assertAll(
                () -> assertEquals(alice.getId(), wallet.getUserId()),
                () -> assertEquals(new BigDecimal("0.00"), wallet.getBalance()),
                () -> assertTrue(wallet.getCategories().isEmpty()),
                () -> assertTrue(wallet.getTransactions().isEmpty()),
                () -> assertTrue(wallet.getBudgets().isEmpty()),
                () -> assertEquals(1, walletRepository.findAll().size()),
                () -> assertTrue(walletRepository.findByUserId(bob.getId()).isEmpty()));
    }

    @Test
    void returnsSameWalletWithoutLosingItsData() {
        Wallet first = service.getOrCreateWallet(alice.getId());
        Category food = addFoodCategory(first);

        first.setBudget(food.getId(), new BigDecimal("1000"));
        addExpense(first, food, "300");

        Wallet second = service.getOrCreateWallet(alice.getId());

        assertAll(
                () -> assertSame(first, second),
                () -> assertEquals(1, walletRepository.findAll().size()),
                () -> assertEquals(new BigDecimal("-300.00"), second.getBalance()),
                () ->
                        assertEquals(
                                new BigDecimal("700.00"),
                                second.getRemainingBudget(food.getId()).orElseThrow()),
                () -> assertEquals(1, second.getTransactions().size()));
    }

    @Test
    void keepsDifferentUsersFinancesSeparate() {
        Wallet aliceWallet = service.getOrCreateWallet(alice.getId());
        Wallet bobWallet = service.getOrCreateWallet(bob.getId());

        Category aliceFood = addFoodCategory(aliceWallet);
        Category bobFood = addFoodCategory(bobWallet);

        aliceWallet.setBudget(aliceFood.getId(), new BigDecimal("1000"));
        bobWallet.setBudget(bobFood.getId(), new BigDecimal("2000"));

        addExpense(aliceWallet, aliceFood, "300");

        assertAll(
                () -> assertNotSame(aliceWallet, bobWallet),
                () -> assertEquals(2, walletRepository.findAll().size()),
                () -> assertEquals(new BigDecimal("-300.00"), aliceWallet.getBalance()),
                () -> assertEquals(new BigDecimal("0.00"), bobWallet.getBalance()),
                () -> assertTrue(bobWallet.getTransactions().isEmpty()),
                () ->
                        assertEquals(
                                new BigDecimal("700.00"),
                                aliceWallet.getRemainingBudget(aliceFood.getId()).orElseThrow()),
                () ->
                        assertEquals(
                                new BigDecimal("2000.00"),
                                bobWallet.getRemainingBudget(bobFood.getId()).orElseThrow()),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> bobWallet.getCategory(aliceFood.getId())));
    }

    @Test
    void rejectsUnknownUserWithoutCreatingWallet() {
        assertThrows(
                IllegalArgumentException.class, () -> service.getOrCreateWallet(UUID.randomUUID()));

        assertTrue(walletRepository.findAll().isEmpty());
    }

    @Test
    void usesWalletAlreadyPresentInRepository() {
        Wallet existing = new Wallet(alice.getId());
        Category food = addFoodCategory(existing);
        addExpense(existing, food, "150");

        walletRepository.save(existing);

        Wallet result = service.getOrCreateWallet(alice.getId());

        assertAll(
                () -> assertSame(existing, result),
                () -> assertEquals(new BigDecimal("150.00"), result.getTotalExpenses()),
                () -> assertEquals(1, walletRepository.findAll().size()));
    }

    private Category addFoodCategory(Wallet wallet) {
        Category category = new Category(UUID.randomUUID(), "Еда", TransactionType.EXPENSE);

        wallet.addCategory(category);
        return category;
    }

    private void addExpense(Wallet wallet, Category category, String amount) {
        wallet.addTransaction(
                new Transaction(
                        UUID.randomUUID(),
                        TransactionType.EXPENSE,
                        category.getId(),
                        new BigDecimal(amount),
                        LocalDate.of(2026, 1, 15),
                        ""));
    }
}
