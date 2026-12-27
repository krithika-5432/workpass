package org.drda.passport.report;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DefectRepository extends JpaRepository<Defect, Long> {

    /** Defects of this work that nobody has reported as fixed, plus those chosen on this report. */
    @Query("""
            select d from Defect d
            where d.inspection.work.id = :workId
              and d.inspection.status = org.drda.passport.report.ReportStatus.VERIFIED
              and d.inspection.withdrawnAt is null
              and (d.fixReport is null or d.fixReport.id = :reportId)
            order by d.id""")
    List<Defect> findFixable(Long workId, Long reportId);

    List<Defect> findByFixReportId(Long reportId);
}
