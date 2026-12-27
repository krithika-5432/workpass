package org.drda.passport.work;

import org.drda.passport.common.NotFoundException;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.dispute.Dispute;
import org.drda.passport.dispute.DisputeRepository;
import org.drda.passport.evidence.EvidenceFile;
import org.drda.passport.evidence.EvidenceRepository;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The second gate. Every page gets its record from here, so the question
 * "may this user see it?" is answered in one place. A refusal looks the same as
 * a missing record.
 */
@Service
@Transactional(readOnly = true)
public class AccessPolicy {

    private final WorkRepository works;
    private final ReportRepository reports;
    private final ContractorRepository contractors;
    private final DisputeRepository disputes;
    private final EvidenceRepository evidence;

    public AccessPolicy(WorkRepository works, ReportRepository reports, ContractorRepository contractors,
                        DisputeRepository disputes, EvidenceRepository evidence) {
        this.works = works;
        this.reports = reports;
        this.contractors = contractors;
        this.disputes = disputes;
        this.evidence = evidence;
    }

    public Contractor contractor(AppUser me, Long id) {
        boolean allowed = switch (me.role()) {
            case ADMIN, REVIEWING_OFFICER, DECISION_OFFICER -> true;
            case CONTRACTOR -> id.equals(me.contractorId());
            case FIELD_ENGINEER -> false;
        };
        return contractors.findById(id).filter(found -> allowed).orElseThrow(NotFoundException::new);
    }

    public Work work(AppUser me, Long id) {
        return works.findById(id).filter(work -> canSee(me, work)).orElseThrow(NotFoundException::new);
    }

    public Work workOfEngineer(AppUser me, Long id) {
        return works.findById(id).filter(work -> isEngineerOf(me, work)).orElseThrow(NotFoundException::new);
    }

    public Report report(AppUser me, Long id) {
        return reports.findById(id).filter(report -> canSee(me, report)).orElseThrow(NotFoundException::new);
    }

    /** A report this officer is responsible for deciding. */
    public Report reportToReview(AppUser me, Long id) {
        return reports.findById(id)
                .filter(report -> reviews(me, report.getWork()) && report.getStatus() != ReportStatus.DRAFT)
                .orElseThrow(NotFoundException::new);
    }

    public Dispute dispute(AppUser me, Long id) {
        return disputes.findById(id).filter(dispute -> canSee(me, dispute)).orElseThrow(NotFoundException::new);
    }

    public EvidenceFile evidence(AppUser me, Long id) {
        return evidence.findById(id).filter(file -> canSee(me, file)).orElseThrow(NotFoundException::new);
    }

    public boolean canSee(AppUser me, Report report) {
        if (report.getStatus() == ReportStatus.VERIFIED) {
            return canSee(me, report.getWork());
        }
        boolean submitted = report.getStatus() != ReportStatus.DRAFT;
        return switch (me.role()) {
            case FIELD_ENGINEER -> isEngineerOf(me, report.getWork());
            case REVIEWING_OFFICER -> submitted && reviews(me, report.getWork());
            case ADMIN -> submitted;
            case DECISION_OFFICER, CONTRACTOR -> false;
        };
    }

    public boolean canSee(AppUser me, Dispute dispute) {
        Work work = dispute.getReport().getWork();
        return switch (me.role()) {
            case REVIEWING_OFFICER -> true;
            case FIELD_ENGINEER -> isEngineerOf(me, work);
            case CONTRACTOR -> isContractorOf(me, work);
            case ADMIN, DECISION_OFFICER -> false;
        };
    }

    public boolean isEngineerOf(AppUser me, Work work) {
        return me.is(Role.FIELD_ENGINEER) && work.getEngineer().getId().equals(me.id());
    }

    private boolean canSee(AppUser me, EvidenceFile file) {
        if (file.getReport() != null) {
            return canSee(me, file.getReport());
        }
        Dispute dispute = file.getMessage().getDispute();
        return dispute == null ? canSee(me, file.getMessage().getReport()) : canSee(me, dispute);
    }

    private boolean canSee(AppUser me, Work work) {
        return switch (me.role()) {
            // A reviewing officer may read any passport, so the works in it must open too.
            case ADMIN, DECISION_OFFICER, REVIEWING_OFFICER -> true;
            case FIELD_ENGINEER -> isEngineerOf(me, work);
            case CONTRACTOR -> isContractorOf(me, work);
        };
    }

    private static boolean isContractorOf(AppUser me, Work work) {
        return me.is(Role.CONTRACTOR) && work.getContractor().getId().equals(me.contractorId());
    }

    private static boolean reviews(AppUser me, Work work) {
        return me.is(Role.REVIEWING_OFFICER) && work.getBlock().getReviewingOfficer() != null
                && work.getBlock().getReviewingOfficer().getId().equals(me.id());
    }
}
