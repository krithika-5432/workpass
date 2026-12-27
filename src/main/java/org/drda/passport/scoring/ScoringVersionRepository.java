package org.drda.passport.scoring;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ScoringVersionRepository extends JpaRepository<ScoringVersion, Long> {

    Optional<ScoringVersion> findFirstByStatus(VersionStatus status);

    Optional<ScoringVersion> findFirstByOrderByVersionNumberDesc();

    List<ScoringVersion> findAllByOrderByVersionNumberDesc();
}
