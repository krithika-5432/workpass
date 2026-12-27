package org.drda.passport.contractor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContractorForm(
        @NotBlank(message = "Enter the contractor's name.") @Size(max = 150) String name,
        @Size(max = 150) String nameTamil,
        @NotBlank(message = "Enter the registration number.")
        @Pattern(regexp = "[A-Za-z0-9/-]{0,40}", message = "Use letters, numbers, / and - only.")
        String registrationNumber,
        @NotBlank(message = "Choose a class.")
        @Pattern(regexp = "Class (I|II|III|IV)|", message = "Choose a class from the list.")
        String contractorClass) {
}
