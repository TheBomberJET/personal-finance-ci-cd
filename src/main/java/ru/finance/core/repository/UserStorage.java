package ru.finance.core.repository;

import java.io.IOException;
import java.util.List;
import ru.finance.core.model.User;

public interface UserStorage {

    void save(List<User> users) throws IOException;

    List<User> load() throws IOException;
}
