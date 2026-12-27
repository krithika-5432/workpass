package org.drda.passport.scoring;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ScoreSnapshotRepository extends JpaRepository<ScoreSnapshot, Long> {

    @EntityGraph(attributePaths = "scoringVersion")
    Optional<ScoreSnapshot> findByContractorIdAndCurrentTrue(Long contractorId);

    List<ScoreSnapshot> findByContractorIdOrderByCalculatedAtAscIdAsc(Long contractorId);

    @EntityGraph(attributePaths = "contractor")
    @Query("select s from ScoreSnapshot s where s.current = true order by s.contractor.name")
    List<ScoreSnapshot> findAllCurrent();

    @Modifying
    @Query("update ScoreSnapshot s set s.current = false where s.contractor.id = :contractorId and s.current = true")
    void closeCurrent(Long contractorId);
}
