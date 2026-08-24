package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;

import javafx.collections.ObservableList;

/** Storage contract for user accounts of every role. */
public interface UserRepository extends CrudRepository<User> {

    /** Case-insensitive lookup used by sign-in. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByRole(Role role);

    /** Read-only observable view for the admin's user table. */
    ObservableList<User> observableUsers();
}
