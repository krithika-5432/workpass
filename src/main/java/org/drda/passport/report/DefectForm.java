package org.drda.passport.report;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

/** One defect row on the inspection form. */
public class DefectForm {

    private DefectCategory category;

    private Severity severity;

    private Cause cause = Cause.CONTRACTOR;

    private String description;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fixDueDate;

    /** An untouched row is ignored. */
    public boolean isBlank() {
        return category == null && severity == null && fixDueDate == null
                && (description == null || description.isBlank());
    }

    public DefectCategory getCategory() {
        return category;
    }

    public void setCategory(DefectCategory category) {
        this.category = category;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public Cause getCause() {
        return cause;
    }

    public void setCause(Cause cause) {
        this.cause = cause;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getFixDueDate() {
        return fixDueDate;
    }

    public void setFixDueDate(LocalDate fixDueDate) {
        this.fixDueDate = fixDueDate;
    }
}
