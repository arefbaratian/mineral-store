package com.aref.mineral_store.user;

import com.aref.mineral_store.common.exception.UserAlreadyExistsException;
import com.aref.mineral_store.user.dto.UserRegistrationRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User registerUser(UserRegistrationRequest request) {

        String username = normalizeOptional(request.username());
        if (username != null) {
            username = username.toLowerCase(Locale.ROOT);
        }
        String phoneNumber = normalizeOptional(request.phoneNumber());
        String email = normalizeOptional(request.email());
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
        }

        // At least one contact method is required
        if (phoneNumber == null && email == null) {
            throw new IllegalArgumentException(
                    "A phone number or email address is required"
            );
        }

        // Check username uniqueness
        if (username != null &&
                userRepository.existsByUsername(username)) {

            throw new UserAlreadyExistsException(
                    "Username is already taken"
            );
        }

        // Check phone number uniqueness
        if (phoneNumber != null &&
                userRepository.existsByPhoneNumber(phoneNumber)) {

            throw new UserAlreadyExistsException(
                    "Phone number is already registered"
            );
        }

        // Check email uniqueness
        if (email != null &&
                userRepository.existsByEmailIgnoreCase(email)) {

            throw new UserAlreadyExistsException(
                    "Email address is already registered"
            );
        }

        User user = new User();

        user.setUsername(username);
        user.setPhoneNumber(phoneNumber);
        user.setEmail(email);

        // Never store the raw password
        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );

        // Public registration always creates a customer
        user.setRole(UserRole.CUSTOMER);

        return userRepository.save(user);
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}