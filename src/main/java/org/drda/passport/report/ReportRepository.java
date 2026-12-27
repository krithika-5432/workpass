package org.drda.passport.report;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReportRepository extends JpaRepository<Report, Long> {

    @EntityGraph(attributePaths = {"createdBy", "verifiedBy"})
    List<Report> findByWorkIdOrderByEventDateDescIdDesc(Long workId);

    boolean existsByWorkIdAndTypeInAndStatus(Long workId, Collection<ReportType> types, ReportStatus status);

    boolean existsByCorrectsId(Long reportId);

    /** Reports in this officer's blocks that wait for a decision, oldest first. */
    @EntityGraph(attributePaths = {"work", "work.contractor", "work.block", "createdBy"})
    @Query("""
            select r from Report r
            where r.status = org.drda.passport.report.ReportStatus.SUBMITTED
              and r.work.block.reviewingOfficer.id = :officerId
            order by r.createdAt, r.id""")
    List<Report> findWaiting(Long officerId);

    @Query("""
            select count(r) from Report r
            where r.status = org.drda.passport.report.ReportStatus.SUBMITTED
              and r.work.block.reviewingOfficer.id = :officerId""")
    long countWaiting(Long officerId);

    @EntityGraph(attributePaths = {"work", "work.contractor"})
    @Query("""
            select r from Report r
            where r.work.engineer.id = :engineerId and (:status is null or r.status = :status)
            order by r.id desc""")
    Page<Report> findOfEngineer(Long engineerId, ReportStatus status, Pageable page);

    long countByWorkEngineerIdAndStatus(Long engineerId, ReportStatus status);

    /** Everything that is verified about one contractor, newest first. */
    @EntityGraph(attributePaths = {"work"})
    @Query("""
            select r from Report r
            where r.work.contractor.id = :contractorId
              and r.status = org.drda.passport.report.ReportStatus.VERIFIED
            order by r.eventDate desc, r.id desc""")
    Page<Report> findTimeline(Long contractorId, Pageable page);

    @EntityGraph(attributePaths = {"work", "defects"})
    @Query("""
            select distinct r from Report r
            where r.work.contractor.id = :contractorId
              and r.status = org.drda.passport.report.ReportStatus.VERIFIED
            order by r.eventDate, r.id""")
    List<Report> findVerified(Long contractorId);

    /** Records used by the summary pages. A record under dispute is left out until it is decided. */
    @EntityGraph(attributePaths = {"work", "work.contractor", "work.block"})
    @Query("""
            select r from Report r
            where r.status = org.drda.passport.report.ReportStatus.VERIFIED
              and r.withdrawnAt is null
              and not exists (select d.id from Dispute d where d.report = r
                    and d.status in (org.drda.passport.dispute.DisputeStatus.OPEN,
                                     org.drda.passport.dispute.DisputeStatus.UNDER_REVIEW))
              and r.type = :type
              and (:blockId is null or r.work.block.id = :blockId)
              and (:from is null or r.eventDate >= :from)
              and (:to is null or r.eventDate <= :to)
            order by r.eventDate desc, r.id desc""")
    List<Report> findCounted(ReportType type, Long blockId, LocalDate from, LocalDate to);
}
