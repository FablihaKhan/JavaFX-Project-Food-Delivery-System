package com.foodexpress.repository.inmemory;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;
import com.foodexpress.repository.UserRepository;

import javafx.collections.ObservableList;

/** In-memory user storage backed by {@link DemoDataStore}. */
public class InMemoryUserRepository extends AbstractInMemoryRepository<User>
        implements UserRepository {

    private final DemoDataStore store;

    public InMemoryUserRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, User> entities() {
        return store.users();
    }

    @Override
    protected ObservableList<User> entityList() {
        return store.userList();
    }

    @Override
    protected long idOf(User user) {
        return user.getId();
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        String normalised = email.trim().toLowerCase();
        return stream().filter(user -> normalised.equals(user.getEmail())).findFirst();
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public List<User> findByRole(Role role) {
        return filter(user -> user.getRole() == role);
    }

    @Override
    public ObservableList<User> observableUsers() {
        return store.userView();
    }
}
