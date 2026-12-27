package org.drda.passport.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.common.Labelled;
import org.drda.passport.user.User;
import org.drda.passport.work.Work;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One record about a work. Every type shares the first group of fields.
 * The other fields live in a detail table, and only the table for this type gets a row.
 */
@Entity
@Table(name = "performance_events")
@SecondaryTable(name = "inspections", pkJoinColumns = @PrimaryKeyJoinColumn(name = "event_id"))
@SecondaryTable(name = "delays", pkJoinColumns = @PrimaryKeyJoinColumn(name = "event_id"))
@SecondaryTable(name = "extensions", pkJoinColumns = @PrimaryKeyJoinColumn(name = "event_id"))
@SecondaryTable(name = "penalties", pkJoinColumns = @PrimaryKeyJoinColumn(name = "event_id"))
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_id")
    private Work work;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ReportType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Cause cause;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ReportStatus status = ReportStatus.DRAFT;

    private LocalDate eventDate;

    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    private LocalDateTime createdAt = IndiaTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;

    private LocalDateTime verifiedAt;

    private String returnReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "corrects_event_id")
    private Report corrects;

    private LocalDateTime withdrawnAt;

    @Version
    private long version;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(table = "inspections", name = "result")
    private InspectionResult inspectionResult;

    @Column(table = "inspections")
    private String notes;

    @OneToMany(mappedBy = "inspection", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Defect> defects = new ArrayList<>();

    @Column(table = "delays", name = "days")
    private Integer delayDays;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(table = "delays", name = "reason")
    private DelayReason delayReason;

    @Column(table = "extensions")
    private Integer extraDays;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(table = "extensions", name = "reason")
    private DelayReason extensionReason;

    @Column(table = "penalties", name = "amount")
    private BigDecimal penaltyAmount;

    @Column(table = "penalties", name = "reason")
    private String penaltyReason;

    @Column(table = "penalties")
    private String orderNumber;

    /** Only verified records that were not withdrawn after a dispute affect a score. */
    public boolean counts() {
        return status == ReportStatus.VERIFIED && withdrawnAt == null;
    }

    public boolean isEditable() {
        return status == ReportStatus.DRAFT || status == ReportStatus.RETURNED;
    }

    public void addDefect(Defect defect) {
        defect.setInspection(this);
        defects.add(defect);
    }

    /** One line that describes the record in lists and in the timeline. */
    public String summary() {
        return switch (type) {
            case INSPECTION -> inspectionSummary();
            case DELAY -> days(delayDays) + " late: " + label(delayReason);
            case EXTENSION -> days(extraDays) + " more allowed: " + label(extensionReason);
            case PENALTY -> "Penalty of " + IndianFormat.rupees(penaltyAmount) + ": " + penaltyReason;
            case COMPLETION -> "Work completed";
            case ABANDONMENT -> "Work abandoned";
        };
    }

    private String inspectionSummary() {
        String result = label(inspectionResult);
        if (defects.isEmpty()) {
            return result;
        }
        return result + ", " + defects.size() + (defects.size() == 1 ? " defect" : " defects");
    }

    private static String days(Integer days) {
        if (days == null) {
            return "Days not entered";
        }
        return days + (days == 1 ? " day" : " days");
    }

    private static String label(Labelled value) {
        return value == null ? "not entered" : value.label();
    }

    public Long getId() {
        return id;
    }

    public Work getWork() {
        return work;
    }

    public void setWork(Work work) {
        this.work = work;
    }

    public ReportType getType() {
        return type;
    }

    public void setType(ReportType type) {
        this.type = type;
    }

    public Cause getCause() {
        return cause;
    }

    public void setCause(Cause cause) {
        this.cause = cause;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public void setStatus(ReportStatus status) {
        this.status = status;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDate eventDate) {
        this.eventDate = eventDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public User getVerifiedBy() {
        return verifiedBy;
    }

    public void setVerifiedBy(User verifiedBy) {
        this.verifiedBy = verifiedBy;
    }

    public LocalDateTime getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(LocalDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public String getReturnReason() {
        return returnReason;
    }

    public void setReturnReason(String returnReason) {
        this.returnReason = returnReason;
    }

    public Report getCorrects() {
        return corrects;
    }

    public void setCorrects(Report corrects) {
        this.corrects = corrects;
    }

    public LocalDateTime getWithdrawnAt() {
        return withdrawnAt;
    }

    public void setWithdrawnAt(LocalDateTime withdrawnAt) {
        this.withdrawnAt = withdrawnAt;
    }

    public long getVersion() {
        return version;
    }

    public InspectionResult getInspectionResult() {
        return inspectionResult;
    }

    public void setInspectionResult(InspectionResult inspectionResult) {
        this.inspectionResult = inspectionResult;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<Defect> getDefects() {
        return defects;
    }

    public Integer getDelayDays() {
        return delayDays;
    }

    public void setDelayDays(Integer delayDays) {
        this.delayDays = delayDays;
    }

    public DelayReason getDelayReason() {
        return delayReason;
    }

    public void setDelayReason(DelayReason delayReason) {
        this.delayReason = delayReason;
    }

    public Integer getExtraDays() {
        return extraDays;
    }

    public void setExtraDays(Integer extraDays) {
        this.extraDays = extraDays;
    }

    public DelayReason getExtensionReason() {
        return extensionReason;
    }

    public void setExtensionReason(DelayReason extensionReason) {
        this.extensionReason = extensionReason;
    }

    public BigDecimal getPenaltyAmount() {
        return penaltyAmount;
    }

    public void setPenaltyAmount(BigDecimal penaltyAmount) {
        this.penaltyAmount = penaltyAmount;
    }

    public String getPenaltyReason() {
        return penaltyReason;
    }

    public void setPenaltyReason(String penaltyReason) {
        this.penaltyReason = penaltyReason;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }
}
