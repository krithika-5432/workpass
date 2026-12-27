package org.drda.passport.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.RuleException;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.notification.NotificationService;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.report.ReportType;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.Work;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** Tests the verification rules alone. Mockito stands in for the database and the other services. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VerificationServiceTest {

    private static final long OFFICER = 1L;
    private static final long ENGINEER = 2L;

    @Mock private ReportRepository reports;
    @Mock private UserRepository users;
    @Mock private AccessPolicy access;
    @Mock private WorkEffects effects;
    @Mock private ScoreService scores;
    @Mock private AuditService audit;
    @Mock private NotificationService notifications;
    @InjectMocks private VerificationService service;

    private final AppUser officer = new AppUser(OFFICER, "Officer", "officer@drda.example", "x",
            Role.REVIEWING_OFFICER, null, true, null);
    private Report report;

    @BeforeEach
    void oneSubmittedReport() {
        Contractor contractor = new Contractor();
        ReflectionTestUtils.setField(contractor, "id", 7L);
        Work work = new Work();
        work.setTitle("Test road");
        work.setContractor(contractor);
        work.setCurrentDueDate(LocalDate.of(2026, 1, 1));

        report = new Report();
        report.setWork(work);
        report.setType(ReportType.PENALTY);
        report.setStatus(ReportStatus.SUBMITTED);
        report.setEventDate(LocalDate.of(2026, 1, 11));
        report.setCreatedBy(user(ENGINEER));
        when(access.reportToReview(any(), anyLong())).thenReturn(report);
        when(users.getReferenceById(OFFICER)).thenReturn(user(OFFICER));
        when(reports.findByWorkIdOrderByEventDateDescIdDesc(any())).thenReturn(List.of());
    }

    @Test
    void verifyingAlsoRecalculatesTheScoreAndWritesTheAuditLog() {
        service.verify(officer, 5L, 0, null);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.VERIFIED);
        verify(scores).recalculate(7L);
        verify(audit).record(eq("Verified report"), eq("Report"), eq(5L), anyString(), anyString());
        verify(notifications).tellContractor(any(), anyString(), anyString());
    }

    @Test
    void nobodyCanVerifyTheirOwnReport() {
        report.setCreatedBy(user(OFFICER));

        assertThatThrownBy(() -> service.verify(officer, 5L, 0, null))
                .isInstanceOf(RuleException.class).hasMessage("You cannot decide a report that you wrote.");
        verify(scores, never()).recalculate(anyLong());
    }

    @Test
    void theSecondOfficerSeesThatItIsAlreadyDecided() {
        report.setStatus(ReportStatus.VERIFIED);

        assertThatThrownBy(() -> service.verify(officer, 5L, 0, null))
                .hasMessage("This report has already been decided.");
    }

    @Test
    void returningNeedsAReason() {
        assertThatThrownBy(() -> service.returnReport(officer, 5L, 0, "  ")).isInstanceOf(RuleException.class);
        assertThat(report.getStatus()).isEqualTo(ReportStatus.SUBMITTED);
    }

    @Test
    void aLateFinishWithoutADelayReportNeedsAnExplanation() {
        report.setType(ReportType.COMPLETION);

        assertThat(service.unexplainedLateDays(report)).isEqualTo(10);
        assertThatThrownBy(() -> service.verify(officer, 5L, 0, "")).hasMessageContaining("10 late days");
        service.verify(officer, 5L, 0, "Rain in the last week");
        assertThat(report.getStatus()).isEqualTo(ReportStatus.VERIFIED);
    }

    private static User user(long id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
