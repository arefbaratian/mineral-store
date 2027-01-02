
package com.aref.mineral_store.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Find a user by their phone number
    Optional<User> findByPhoneNumber(String phoneNumber);

    // Find a user by their email address (case-insensitive)
    Optional<User> findByEmailIgnoreCase(String email);

    // Check whether a phone number is already registered
    boolean existsByPhoneNumber(String phoneNumber);

    // Check whether an email address is already registered
    boolean existsByEmailIgnoreCase(String email);

    // Check whether a username is already taken
    boolean existsByUsername(String username);
}
