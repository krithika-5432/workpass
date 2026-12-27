package org.drda.passport.work;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WorkRepository extends JpaRepository<Work, Long> {

    // Engineers, officers and contractors see only their own works. For other
    // roles these three values are null, which matches every work.
    String FILTER = """
             from Work w
            where (:engineerId is null or w.engineer.id = :engineerId)
              and (:officerId is null or w.block.reviewingOfficer.id = :officerId)
              and (:contractorId is null or w.contractor.id = :contractorId)
              and (:q = '' or lower(w.title) like lower(concat('%', :q, '%'))
                           or lower(w.contractor.name) like lower(concat('%', :q, '%')))
              and (:blockId is null or w.block.id = :blockId)
              and (:status is null or w.status = :status)
              and (:active = false or w.status in (org.drda.passport.work.WorkStatus.AWARDED,
                                                   org.drda.passport.work.WorkStatus.IN_PROGRESS))
              and (:dueFrom is null or w.currentDueDate >= :dueFrom)
              and (:dueTo is null or w.currentDueDate <= :dueTo)
            """;

    @EntityGraph(attributePaths = {"contractor", "block", "engineer"})
    @Query("select w" + FILTER + " order by w.currentDueDate desc, w.id desc")
    Page<Work> search(Long engineerId, Long officerId, Long contractorId, String q, Long blockId,
                      WorkStatus status, boolean active, LocalDate dueFrom, LocalDate dueTo, Pageable page);

    List<Work> findByContractorIdOrderByIdAsc(Long contractorId);

    boolean existsByEngineerId(Long userId);

    long countByStatus(WorkStatus status);
}
