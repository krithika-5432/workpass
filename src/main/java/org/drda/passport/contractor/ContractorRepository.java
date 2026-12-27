package org.drda.passport.contractor;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.drda.passport.scoring.Grade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ContractorRepository extends JpaRepository<Contractor, Long> {

    List<Contractor> findAllByOrderByName();

    List<Contractor> findByActiveTrueOrderByName();

    Optional<Contractor> findByRegistrationNumberIgnoreCase(String registrationNumber);

    Optional<Contractor> findByPassportCode(String passportCode);

    @Query("select c.id from Contractor c order by c.id")
    List<Long> findAllIds();

    @Query("select distinct c.contractorClass from Contractor c order by c.contractorClass")
    List<String> findClasses();

    /** Other calculations for this contractor wait until this one is saved. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contractor c where c.id = :id")
    Optional<Contractor> findAndLock(Long id);

    /** An empty filter matches everything. The value 'none' finds contractors without a score. */
    @Query("""
            select new org.drda.passport.contractor.ContractorRow(
                c.id, c.name, c.nameTamil, c.registrationNumber, c.contractorClass,
                (select count(w) from Work w where w.contractor = c
                    and w.status = org.drda.passport.work.WorkStatus.COMPLETED),
                s.score, s.grade, s.abandonmentFlag, s.delayFlag, s.defectFlag)
            from Contractor c left join ScoreSnapshot s on s.contractor = c and s.current = true
            where (:q = '' or lower(c.name) like lower(concat('%', :q, '%'))
                           or lower(c.registrationNumber) like lower(concat('%', :q, '%'))
                           or c.passportCode = replace(:q, '-', ''))
              and (:contractorClass = '' or c.contractorClass = :contractorClass)
              and (:grade is null or s.grade = :grade)
              and (:unscored = false or s.score is null)
              and (:blockId is null or exists (select w.id from Work w
                    where w.contractor = c and w.block.id = :blockId))
              and (:flag = ''
                   or (:flag = 'any' and (s.abandonmentFlag = true or s.delayFlag = true or s.defectFlag = true))
                   or (:flag = 'abandonment' and s.abandonmentFlag = true)
                   or (:flag = 'delays' and s.delayFlag = true)
                   or (:flag = 'defects' and s.defectFlag = true))
            order by c.name, c.id""")
    Page<ContractorRow> search(String q, String contractorClass, Grade grade, boolean unscored,
                               Long blockId, String flag, Pageable page);
}
