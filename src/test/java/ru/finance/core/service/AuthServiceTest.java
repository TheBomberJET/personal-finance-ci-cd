package ru.finance.core.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.finance.core.model.User;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

class AuthServiceTest {

    private InMemoryUserRepository repository;
    private AuthService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryUserRepository();

        service = new AuthService(repository, new Pbkdf2PasswordHasher());
    }

    @Test
    void registersUserAndAuthenticatesIgnoringLoginCase() {
        User registered = service.register("  Alice  ", "Secret123");

        User authenticated = service.authenticate("ALICE", "Secret123");

        assertAll(
                () -> assertEquals("alice", registered.getLogin()),
                () -> assertEquals(registered.getId(), authenticated.getId()),
                () -> assertNotEquals("Secret123", registered.getPasswordHash()),
                () -> assertEquals(1, repository.findAll().size()),
                () ->
                        assertEquals(
                                registered.getId(),
                                repository.findById(registered.getId()).orElseThrow().getId()));
    }

    @Test
    void rejectsDuplicateLoginWithoutReplacingOriginalUser() {
        User original = service.register("alice", "Secret123");

        assertThrows(IllegalArgumentException.class, () -> service.register("ALICE", "Another123"));

        User authenticated = service.authenticate("alice", "Secret123");

        assertEquals(1, repository.findAll().size());
        assertEquals(original.getId(), authenticated.getId());

        assertThrows(
                IllegalArgumentException.class, () -> service.authenticate("alice", "Another123"));
    }

    @Test
    void supportsIndependentAccountsForMultipleUsers() {
        User alice = service.register("alice", "Alice123");
        User bob = service.register("bob", "BobSecret123");

        assertAll(
                () -> assertNotEquals(alice.getId(), bob.getId()),
                () -> assertEquals(2, repository.findAll().size()),
                () ->
                        assertEquals(
                                alice.getId(), service.authenticate("alice", "Alice123").getId()),
                () ->
                        assertEquals(
                                bob.getId(), service.authenticate("bob", "BobSecret123").getId()),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> service.authenticate("alice", "BobSecret123")),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> service.authenticate("bob", "Alice123")));
    }

    @Test
    void usesSameErrorForUnknownUserAndWrongPassword() {
        service.register("alice", "Secret123");

        IllegalArgumentException unknownUser =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> service.authenticate("unknown", "Secret123"));

        IllegalArgumentException wrongPassword =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> service.authenticate("alice", "Wrong123"));

        assertEquals("Неверный логин или пароль", unknownUser.getMessage());
        assertEquals(unknownUser.getMessage(), wrongPassword.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ab", "bad login", "логин", "john@example.com"})
    void rejectsInvalidLoginWithoutCreatingAccount(String login) {
        assertThrows(IllegalArgumentException.class, () -> service.register(login, "Secret123"));

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void rejectsWeakPasswordWithoutCreatingAccount() {
        assertThrows(IllegalArgumentException.class, () -> service.register("alice", "short"));

        assertTrue(repository.findAll().isEmpty());
        assertTrue(repository.findByLogin("alice").isEmpty());
    }
}
