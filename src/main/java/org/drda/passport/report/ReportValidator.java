package org.drda.passport.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.RuleException;
import org.drda.passport.evidence.EvidenceService;
import org.drda.passport.work.Work;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;

/**
 * Checks what the engineer typed. A draft may have empty fields, but whatever
 * is filled in must make sense. Submitting needs every field.
 */
@Component
class ReportValidator {

    private final EvidenceService evidence;

    ReportValidator(EvidenceService evidence) {
        this.evidence = evidence;
    }

    void check(ReportForm form, Work work, long storedFiles, boolean submit, BindingResult errors) {
        checkDate(form.getEventDate(), work, submit, errors);
        checkLength("description", form.getDescription(), 2000, errors);

        switch (form.getType()) {
            case INSPECTION -> checkInspection(form, submit, errors);
            case DELAY -> {
                checkDays("delayDays", form.getDelayDays(), submit, errors);
                required("reason", form.getReason(), "Choose a reason.", submit, errors);
                required("cause", form.getCause(), "Choose a cause.", submit, errors);
            }
            case EXTENSION -> {
                checkDays("extraDays", form.getExtraDays(), submit, errors);
                required("reason", form.getReason(), "Choose a reason.", submit, errors);
                required("cause", form.getCause(), "Choose a cause.", submit, errors);
            }
            case PENALTY -> checkPenalty(form, work, submit, errors);
            case COMPLETION -> { }
            case ABANDONMENT -> {
                required("cause", form.getCause(), "Choose a cause.", submit, errors);
                required("description", form.getDescription(), "Explain what happened.", submit, errors);
            }
        }

        try {
            evidence.check(EvidenceService.chosen(form.getFiles()), storedFiles);
        } catch (RuleException e) {
            errors.rejectValue("files", "files", e.getMessage() + " Choose your files again.");
        }
    }

    private void checkDate(LocalDate date, Work work, boolean submit, BindingResult errors) {
        required("eventDate", date, "Enter the date.", submit, errors);
        if (date != null && date.isAfter(IndiaTime.today())) {
            errors.rejectValue("eventDate", "future", "The date cannot be in the future.");
        }
        if (date != null && date.isBefore(work.getStartDate())) {
            errors.rejectValue("eventDate", "early", "The date cannot be before the work started.");
        }
    }

    private void checkInspection(ReportForm form, boolean submit, BindingResult errors) {
        required("inspectionResult", form.getInspectionResult(), "Choose a result.", submit, errors);
        required("notes", form.getNotes(), "Write what you saw.", submit, errors);
        checkLength("notes", form.getNotes(), 5000, errors);

        List<DefectForm> defects = form.getDefects();
        boolean anyDefect = false;
        for (int i = 0; i < defects.size(); i++) {
            DefectForm defect = defects.get(i);
            if (defect == null || defect.isBlank()) {
                continue;
            }
            anyDefect = true;
            String row = "defects[" + i + "].";
            required(row + "category", defect.getCategory(), "Choose a category.", submit, errors);
            required(row + "severity", defect.getSeverity(), "Choose a severity.", submit, errors);
            required(row + "description", defect.getDescription(), "Describe the defect.", submit, errors);
            required(row + "fixDueDate", defect.getFixDueDate(), "Enter the fix date.", submit, errors);
            checkLength(row + "description", defect.getDescription(), 500, errors);
            if (defect.getFixDueDate() != null && form.getEventDate() != null
                    && defect.getFixDueDate().isBefore(form.getEventDate())) {
                errors.rejectValue(row + "fixDueDate", "early", "The fix date cannot be before the inspection.");
            }
        }
        if (submit && form.getInspectionResult() == InspectionResult.SATISFACTORY && anyDefect) {
            errors.rejectValue("inspectionResult", "mismatch", "Choose another result, or remove the defects.");
        }
        if (submit && form.getInspectionResult() == InspectionResult.DEFECTS_FOUND && !anyDefect) {
            errors.rejectValue("inspectionResult", "mismatch", "Add at least one defect, or choose another result.");
        }
    }

    private void checkPenalty(ReportForm form, Work work, boolean submit, BindingResult errors) {
        BigDecimal amount = form.getPenaltyAmount();
        required("penaltyAmount", amount, "Enter the amount.", submit, errors);
        required("penaltyReason", form.getPenaltyReason(), "Enter the reason.", submit, errors);
        required("orderNumber", form.getOrderNumber(), "Enter the order number.", submit, errors);
        checkLength("penaltyReason", form.getPenaltyReason(), 500, errors);
        checkLength("orderNumber", form.getOrderNumber(), 60, errors);
        if (amount != null && (amount.signum() <= 0 || amount.scale() > 2)) {
            errors.rejectValue("penaltyAmount", "amount", "Enter an amount above 0 with up to 2 decimal places.");
        } else if (amount != null && amount.compareTo(work.getContractValue()) > 0) {
            errors.rejectValue("penaltyAmount", "amount", "The penalty cannot be more than the contract value.");
        }
    }

    private void checkDays(String field, Integer days, boolean submit, BindingResult errors) {
        required(field, days, "Enter the number of days.", submit, errors);
        if (days != null && (days < 1 || days > 3650)) {
            errors.rejectValue(field, "days", "Enter a number from 1 to 3650.");
        }
    }

    private static void checkLength(String field, String value, int max, BindingResult errors) {
        if (value != null && value.length() > max) {
            errors.rejectValue(field, "length", "Use " + max + " characters or fewer.");
        }
    }

    // A field that could not be read already has its own error.
    private static void required(String field, Object value, String message, boolean submit, BindingResult errors) {
        boolean empty = value == null || value instanceof String text && text.isBlank();
        if (submit && empty && !errors.hasFieldErrors(field)) {
            errors.rejectValue(field, "required", message);
        }
    }
}
