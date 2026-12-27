package org.drda.passport.block;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockRepository extends JpaRepository<Block, Long> {

    @EntityGraph(attributePaths = "reviewingOfficer")
    List<Block> findAllByOrderByName();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByReviewingOfficerId(Long userId);
}
