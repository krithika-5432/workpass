package org.drda.passport.work;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;

public record WorkForm(
        @NotBlank(message = "Enter a title.") @Size(max = 200) String title,
        @NotNull(message = "Choose a contractor.") Long contractorId,
        @NotNull(message = "Choose a block.") Long blockId,
        @NotNull(message = "Choose a field engineer.") Long engineerId,
        @NotNull(message = "Enter the contract value.")
        @DecimalMin(value = "1", message = "Enter a value of Rs 1 or more.")
        @Digits(integer = 13, fraction = 2, message = "Enter an amount with up to 2 decimal places.")
        BigDecimal contractValue,
        @NotNull(message = "Enter the start date.")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @NotNull(message = "Enter the due date.")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate) {

    static WorkForm of(Work work) {
        return new WorkForm(work.getTitle(), work.getContractor().getId(), work.getBlock().getId(),
                work.getEngineer().getId(), work.getContractValue(), work.getStartDate(),
                work.getOriginalDueDate());
    }
}
