package org.drda.passport.dispute;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DisputeRepository extends JpaRepository<Dispute, Long> {

    boolean existsByReportId(Long reportId);

    List<Dispute> findByReportIdIn(Collection<Long> reportIds);

    @EntityGraph(attributePaths = {"report", "report.work", "report.work.contractor"})
    @Query("""
            select d from Dispute d
            where (:contractorId is null or d.report.work.contractor.id = :contractorId)
              and (:engineerId is null or d.report.work.engineer.id = :engineerId)
              and (:status is null or d.status = :status)
              and (:waiting = false or d.status in (org.drda.passport.dispute.DisputeStatus.OPEN,
                                                    org.drda.passport.dispute.DisputeStatus.UNDER_REVIEW))
            order by d.id desc""")
    Page<Dispute> search(Long contractorId, Long engineerId, DisputeStatus status, boolean waiting, Pageable page);

    /** Records that were already disputed on that day and are not decided yet. They must not lower the score. */
    @Query("""
            select d.report.id from Dispute d
            where d.report.work.contractor.id = :contractorId
              and d.createdAt <= :asOf
              and d.status in (org.drda.passport.dispute.DisputeStatus.OPEN,
                               org.drda.passport.dispute.DisputeStatus.UNDER_REVIEW)""")
    Set<Long> findDisputedReportIds(Long contractorId, LocalDateTime asOf);

    /** Undecided disputes that this officer is allowed to decide. */
    @Query("""
            select count(d) from Dispute d
            where d.status in (org.drda.passport.dispute.DisputeStatus.OPEN,
                               org.drda.passport.dispute.DisputeStatus.UNDER_REVIEW)
              and d.report.verifiedBy.id <> :officerId""")
    long countToDecide(Long officerId);
}
