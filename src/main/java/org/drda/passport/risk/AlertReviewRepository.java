package org.drda.passport.risk;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertReviewRepository extends JpaRepository<AlertReview, Long> {

    @EntityGraph(attributePaths = "reviewedBy")
    List<AlertReview> findByContractorIdOrderById(Long contractorId);
}
