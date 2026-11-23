package ru.finance.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.finance.core.model.User;
import ru.finance.core.service.AuthService;
import ru.finance.infrastructure.repository.InMemoryUserRepository;
import ru.finance.infrastructure.security.Pbkdf2PasswordHasher;

class JsonUserStorageTest {

    @TempDir Path directory;

    @Test
    void returnsEmptyListWhenFileDoesNotExist() throws IOException {
        assertTrue(storage().load().isEmpty());
    }

    @Test
    void savesAndLoadsEmptyUserList() throws IOException {
        storage().save(List.of());

        assertTrue(Files.exists(userFile()));
        assertTrue(storage().load().isEmpty());
    }

    @Test
    void restoresAccountsAndAllowsAuthenticationAfterRestart() throws IOException {
        InMemoryUserRepository originalRepository = new InMemoryUserRepository();

        AuthService originalAuth = new AuthService(originalRepository, new Pbkdf2PasswordHasher());

        User alice = originalAuth.register("alice", "AliceSecret123");
        User bob = originalAuth.register("bob", "BobSecret123");

        storage().save(originalRepository.findAll());

        InMemoryUserRepository restoredRepository = new InMemoryUserRepository();

        for (User user : storage().load()) {
            restoredRepository.add(user);
        }

        AuthService restoredAuth = new AuthService(restoredRepository, new Pbkdf2PasswordHasher());

        User restoredAlice = restoredAuth.authenticate("ALICE", "AliceSecret123");
        User restoredBob = restoredAuth.authenticate("bob", "BobSecret123");

        String savedJson = Files.readString(userFile(), StandardCharsets.UTF_8);

        assertAll(
                () -> assertEquals(alice.getId(), restoredAlice.getId()),
                () -> assertEquals(bob.getId(), restoredBob.getId()),
                () -> assertEquals(alice.getPasswordHash(), restoredAlice.getPasswordHash()),
                () -> assertEquals(bob.getPasswordHash(), restoredBob.getPasswordHash()),
                () -> assertNotSame(alice, restoredAlice),
                () -> assertEquals(2, restoredRepository.findAll().size()),
                () -> assertFalse(savedJson.contains("AliceSecret123")),
                () -> assertFalse(savedJson.contains("BobSecret123")),
                () ->
                        assertThrows(
                                IllegalArgumentException.class,
                                () -> restoredAuth.authenticate("alice", "WrongSecret123")));
    }

    @Test
    void replacesPreviouslySavedUserList() throws IOException {
        User alice = createUser("alice");
        User bob = createUser("bob");

        storage().save(List.of(alice, bob));
        storage().save(List.of(bob));

        List<User> loaded = storage().load();

        assertEquals(1, loaded.size());
        assertEquals(bob.getId(), loaded.get(0).getId());

        try (var files = Files.list(userFile().getParent())) {
            assertEquals(1L, files.count());
        }
    }

    @Test
    void rejectsDuplicateIdsWithoutOverwritingExistingFile() throws IOException {
        User alice = createUser("alice");

        storage().save(List.of(alice));

        User duplicate = new User(alice.getId(), "bob", "test-hash-bob");

        assertThrows(
                IllegalArgumentException.class, () -> storage().save(List.of(alice, duplicate)));

        List<User> loaded = storage().load();

        assertEquals(1, loaded.size());
        assertEquals(alice.getId(), loaded.get(0).getId());
        assertEquals("alice", loaded.get(0).getLogin());
    }

    @Test
    void rejectsDuplicateLoginsInFileIgnoringCaseAndSpaces() throws IOException {
        storage().save(List.of(createUser("alice"), createUser("bob")));

        JsonObject root = readJson();
        root.getAsJsonArray("users").get(1).getAsJsonObject().addProperty("login", " ALICE ");

        writeJson(root);

        assertThrows(IOException.class, () -> storage().load());
    }

    @Test
    void reportsMalformedFileInsteadOfReturningEmptyList() throws IOException {
        Files.createDirectories(userFile().getParent());
        Files.writeString(userFile(), "{ broken json", StandardCharsets.UTF_8);

        assertThrows(IOException.class, () -> storage().load());
    }

    @Test
    void rejectsUnsupportedFormat() throws IOException {
        storage().save(List.of(createUser("alice")));

        JsonObject root = readJson();
        root.addProperty("format", "unknown-format");
        writeJson(root);

        assertThrows(IOException.class, () -> storage().load());
    }

    @Test
    void rejectsUserWithoutPasswordHash() throws IOException {
        storage().save(List.of(createUser("alice")));

        JsonObject root = readJson();
        root.getAsJsonArray("users").get(0).getAsJsonObject().remove("passwordHash");

        writeJson(root);

        assertThrows(IOException.class, () -> storage().load());
    }

    private JsonUserStorage storage() {
        return new JsonUserStorage(userFile());
    }

    private Path userFile() {
        return directory.resolve("data").resolve("users.json");
    }

    private User createUser(String login) {
        return new User(UUID.randomUUID(), login, "test-hash-" + login);
    }

    private JsonObject readJson() throws IOException {
        return JsonParser.parseString(Files.readString(userFile(), StandardCharsets.UTF_8))
                .getAsJsonObject();
    }

    private void writeJson(JsonObject root) throws IOException {
        Files.writeString(userFile(), root.toString(), StandardCharsets.UTF_8);
    }
}
