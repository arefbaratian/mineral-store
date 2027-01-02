package com.aref.mineral_store.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserRegistrationRequest(

        @Size(max = 50)
        String username,

        @Pattern(regexp = "^\\+[1-9]\\d{1,14}$")
        String phoneNumber,

        @Email
        @Size(max = 254)
        String email,

        @NotBlank
        @Size(min = 8, max = 128)
        String password

) {
}