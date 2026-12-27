package org.drda.passport.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

/** What the engineer typed. The page shows only the fields for this type. */
public class ReportForm {

    private ReportType type;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate eventDate;

    private Cause cause;

    private String description;

    private InspectionResult inspectionResult;

    private String notes;

    private List<DefectForm> defects = new ArrayList<>();

    private List<Long> fixedDefects = new ArrayList<>();

    private Integer delayDays;

    private DelayReason reason;

    private Integer extraDays;

    private BigDecimal penaltyAmount;

    private String penaltyReason;

    private String orderNumber;

    private List<MultipartFile> files = new ArrayList<>();

    public ReportType getType() {
        return type;
    }

    public void setType(ReportType type) {
        this.type = type;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDate eventDate) {
        this.eventDate = eventDate;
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

    public List<DefectForm> getDefects() {
        return defects;
    }

    public void setDefects(List<DefectForm> defects) {
        this.defects = defects;
    }

    public List<Long> getFixedDefects() {
        return fixedDefects;
    }

    public void setFixedDefects(List<Long> fixedDefects) {
        this.fixedDefects = fixedDefects;
    }

    public Integer getDelayDays() {
        return delayDays;
    }

    public void setDelayDays(Integer delayDays) {
        this.delayDays = delayDays;
    }

    public DelayReason getReason() {
        return reason;
    }

    public void setReason(DelayReason reason) {
        this.reason = reason;
    }

    public Integer getExtraDays() {
        return extraDays;
    }

    public void setExtraDays(Integer extraDays) {
        this.extraDays = extraDays;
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

    public List<MultipartFile> getFiles() {
        return files;
    }

    public void setFiles(List<MultipartFile> files) {
        this.files = files;
    }
}
