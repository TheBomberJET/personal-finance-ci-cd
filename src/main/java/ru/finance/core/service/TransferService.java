package ru.finance.core.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import ru.finance.core.model.Category;
import ru.finance.core.model.Transaction;
import ru.finance.core.model.TransactionType;
import ru.finance.core.model.User;
import ru.finance.core.model.Wallet;
import ru.finance.core.repository.UserRepository;

public final class TransferService {

    private static final String TRANSFER_CATEGORY = "Переводы";

    private final UserRepository userRepository;
    private final WalletService walletService;

    public TransferService(UserRepository userRepository, WalletService walletService) {
        this.userRepository =
                Objects.requireNonNull(userRepository, "Не указано хранилище пользователей");
        this.walletService = Objects.requireNonNull(walletService, "Не указан сервис кошельков");
    }

    public UUID transfer(
            UUID senderUserId,
            String recipientLogin,
            BigDecimal amount,
            LocalDate date,
            String description) {
        Objects.requireNonNull(senderUserId, "Не указан отправитель");

        User sender =
                userRepository
                        .findById(senderUserId)
                        .orElseThrow(() -> new IllegalArgumentException("Отправитель не найден"));

        User recipient =
                userRepository
                        .findByLogin(recipientLogin)
                        .orElseThrow(() -> new IllegalArgumentException("Получатель не найден"));

        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException("Нельзя перевести деньги самому себе");
        }

        Wallet senderWallet = walletService.getOrCreateWallet(sender.getId());
        Wallet recipientWallet = walletService.getOrCreateWallet(recipient.getId());

        Category expenseCategory = findTransferCategory(senderWallet, TransactionType.EXPENSE);
        Category incomeCategory = findTransferCategory(recipientWallet, TransactionType.INCOME);

        UUID transferId = UUID.randomUUID();

        Transaction expense =
                new Transaction(
                        transferId,
                        TransactionType.EXPENSE,
                        expenseCategory.getId(),
                        amount,
                        date,
                        buildDescription(
                                "Перевод пользователю " + recipient.getLogin(), description));

        Transaction income =
                new Transaction(
                        transferId,
                        TransactionType.INCOME,
                        incomeCategory.getId(),
                        expense.getAmount(),
                        date,
                        buildDescription(
                                "Перевод от пользователя " + sender.getLogin(), description));

        ensureTransactionIdAvailable(senderWallet, transferId);
        ensureTransactionIdAvailable(recipientWallet, transferId);

        addCategoryIfMissing(senderWallet, expenseCategory);
        addCategoryIfMissing(recipientWallet, incomeCategory);

        senderWallet.addTransaction(expense);
        recipientWallet.addTransaction(income);

        return transferId;
    }

    private Category findTransferCategory(Wallet wallet, TransactionType type) {
        return wallet.getCategories().stream()
                .filter(category -> category.getType() == type)
                .filter(category -> category.getName().equalsIgnoreCase(TRANSFER_CATEGORY))
                .findFirst()
                .orElseGet(() -> new Category(UUID.randomUUID(), TRANSFER_CATEGORY, type));
    }

    private void addCategoryIfMissing(Wallet wallet, Category category) {
        boolean exists =
                wallet.getCategories().stream()
                        .anyMatch(existing -> existing.getId().equals(category.getId()));

        if (!exists) {
            wallet.addCategory(category);
        }
    }

    private void ensureTransactionIdAvailable(Wallet wallet, UUID transactionId) {
        boolean exists =
                wallet.getTransactions().stream()
                        .anyMatch(transaction -> transaction.getId().equals(transactionId));

        if (exists) {
            throw new IllegalStateException("Идентификатор перевода уже используется");
        }
    }

    private String buildDescription(String prefix, String description) {
        if (description == null || description.isBlank()) {
            return prefix;
        }

        return prefix + ". " + description.strip();
    }
}
