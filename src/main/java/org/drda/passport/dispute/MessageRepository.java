package org.drda.passport.dispute;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<RecordMessage, Long> {

    @EntityGraph(attributePaths = "author")
    List<RecordMessage> findByDisputeIdOrderById(Long disputeId);

    @EntityGraph(attributePaths = "author")
    List<RecordMessage> findByReportIdAndDisputeIsNullOrderById(Long reportId);
}
