package org.drda.passport.evidence;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvidenceRepository extends JpaRepository<EvidenceFile, Long> {

    List<EvidenceFile> findByReportIdOrderById(Long reportId);

    List<EvidenceFile> findByReportIdInOrderByIdDesc(Collection<Long> reportIds);

    List<EvidenceFile> findByMessageIdInOrderById(Collection<Long> messageIds);

    /** Files of a contractor's verified records that are also attached to another of its verified records. */
    @EntityGraph(attributePaths = {"report", "report.work"})
    @Query("""
            select e from EvidenceFile e
            where e.report.work.contractor.id = :contractorId
              and e.report.status = org.drda.passport.report.ReportStatus.VERIFIED
              and exists (select other.id from EvidenceFile other
                    where other.sha256 = e.sha256 and other.report <> e.report
                      and other.report.work.contractor.id = :contractorId
                      and other.report.status = org.drda.passport.report.ReportStatus.VERIFIED)
            order by e.id""")
    List<EvidenceFile> findReused(Long contractorId);

    long countByReportId(Long reportId);
}
