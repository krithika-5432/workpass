package org.drda.passport.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserForm(
        @NotBlank(message = "Enter the person's name.") @Size(max = 100) String name,
        @NotBlank(message = "Enter an email address.")
        @Email(message = "Enter a valid email address.") @Size(max = 190) String email,
        @NotNull(message = "Choose a role.") Role role,
        Long contractorId,
        String temporaryPassword) {
}
