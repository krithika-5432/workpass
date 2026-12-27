package org.drda.passport.work;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgressRepository extends JpaRepository<ProgressUpdate, Long> {

    @EntityGraph(attributePaths = "createdBy")
    List<ProgressUpdate> findByWorkIdOrderByIdDesc(Long workId);
}
