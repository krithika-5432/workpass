package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
import jakarta.persistence.Table;
import org.drda.passport.contractor.Contractor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "score_snapshots")
public class ScoreSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contractor_id")
    private Contractor contractor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scoring_version_id")
    private ScoringVersion scoringVersion;

    private BigDecimal score;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Grade grade;

    private int worksUsed;

    private boolean abandonmentFlag;

    private boolean delayFlag;

    private boolean defectFlag;

    @JdbcTypeCode(SqlTypes.JSON)
    private String breakdown;

    @Column(name = "is_current")
    private boolean current = true;

    private LocalDateTime calculatedAt;

    public boolean isFlagged() {
        return abandonmentFlag || delayFlag || defectFlag;
    }

    public Long getId() {
        return id;
    }

    public Contractor getContractor() {
        return contractor;
    }

    public void setContractor(Contractor contractor) {
        this.contractor = contractor;
    }

    public ScoringVersion getScoringVersion() {
        return scoringVersion;
    }

    public void setScoringVersion(ScoringVersion scoringVersion) {
        this.scoringVersion = scoringVersion;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public Grade getGrade() {
        return grade;
    }

    public void setGrade(Grade grade) {
        this.grade = grade;
    }

    public int getWorksUsed() {
        return worksUsed;
    }

    public void setWorksUsed(int worksUsed) {
        this.worksUsed = worksUsed;
    }

    public boolean isAbandonmentFlag() {
        return abandonmentFlag;
    }

    public void setAbandonmentFlag(boolean abandonmentFlag) {
        this.abandonmentFlag = abandonmentFlag;
    }

    public boolean isDelayFlag() {
        return delayFlag;
    }

    public void setDelayFlag(boolean delayFlag) {
        this.delayFlag = delayFlag;
    }

    public boolean isDefectFlag() {
        return defectFlag;
    }

    public void setDefectFlag(boolean defectFlag) {
        this.defectFlag = defectFlag;
    }

    public String getBreakdown() {
        return breakdown;
    }

    public void setBreakdown(String breakdown) {
        this.breakdown = breakdown;
    }

    public boolean isCurrent() {
        return current;
    }

    public void setCurrent(boolean current) {
        this.current = current;
    }

    public LocalDateTime getCalculatedAt() {
        return calculatedAt;
    }

    public void setCalculatedAt(LocalDateTime calculatedAt) {
        this.calculatedAt = calculatedAt;
    }
}
