package org.drda.passport.report;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "defects")
public class Defect {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inspection_id")
    private Report inspection;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private DefectCategory category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Cause cause = Cause.CONTRACTOR;

    private String description;

    private LocalDate fixDueDate;

    private LocalDate fixedOn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fix_inspection_id")
    private Report fixReport;

    /** A fix counts only after the inspection that confirmed it is verified. */
    public boolean isFixed() {
        return fixedOn != null && fixReport != null && fixReport.counts();
    }

    public boolean isFixedOnTime() {
        return isFixed() && !fixedOn.isAfter(fixDueDate);
    }

    public Long getId() {
        return id;
    }

    public Report getInspection() {
        return inspection;
    }

    public void setInspection(Report inspection) {
        this.inspection = inspection;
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

    public LocalDate getFixedOn() {
        return fixedOn;
    }

    public void setFixedOn(LocalDate fixedOn) {
        this.fixedOn = fixedOn;
    }

    public Report getFixReport() {
        return fixReport;
    }

    public void setFixReport(Report fixReport) {
        this.fixReport = fixReport;
    }
}
