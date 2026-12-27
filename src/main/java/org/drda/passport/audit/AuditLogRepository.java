package org.drda.passport.audit;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @EntityGraph(attributePaths = "user")
    List<AuditLog> findByRecordTypeAndRecordIdOrderById(String recordType, Long recordId);

    @EntityGraph(attributePaths = "user")
    @Query("""
            select a from AuditLog a left join a.user u
            where (:q = '' or lower(a.action) like lower(concat('%', :q, '%'))
                           or lower(u.name) like lower(concat('%', :q, '%')))
              and (:recordType = '' or a.recordType = :recordType)
              and (:recordId is null or a.recordId = :recordId)
              and (:from is null or a.createdAt >= :from)
              and (:before is null or a.createdAt < :before)
            order by a.id desc""")
    Page<AuditLog> search(String q, String recordType, Long recordId, LocalDateTime from,
                          LocalDateTime before, Pageable page);
}
