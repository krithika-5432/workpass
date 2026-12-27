package org.drda.passport.risk;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.drda.passport.common.IndiaTime;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.user.User;

/** What an official found after looking at an alert. */
@Entity
@Table(name = "alert_reviews")
public class AlertReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contractor_id")
    private Contractor contractor;

    private String alertKey;

    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    private LocalDateTime reviewedAt = IndiaTime.now();

    protected AlertReview() {
    }

    AlertReview(Contractor contractor, String alertKey, String note, User reviewedBy) {
        this.contractor = contractor;
        this.alertKey = alertKey;
        this.note = note;
        this.reviewedBy = reviewedBy;
    }

    public Long getId() {
        return id;
    }

    public Contractor getContractor() {
        return contractor;
    }

    public String getAlertKey() {
        return alertKey;
    }

    public String getNote() {
        return note;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }
}
