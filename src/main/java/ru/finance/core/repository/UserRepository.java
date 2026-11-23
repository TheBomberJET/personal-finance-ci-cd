package ru.finance.core.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.finance.core.model.User;

public interface UserRepository {

    void add(User user);

    Optional<User> findByLogin(String login);

    Optional<User> findById(UUID id);

    List<User> findAll();
}
