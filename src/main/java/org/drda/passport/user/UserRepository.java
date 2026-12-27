package org.drda.passport.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findByRoleAndActiveTrueOrderByName(Role role);

    List<User> findByContractorIdAndActiveTrue(Long contractorId);

    long countByActiveTrue();

    @Query("""
            select u from User u
            where (:q = '' or lower(u.name) like lower(concat('%', :q, '%'))
                           or lower(u.email) like lower(concat('%', :q, '%')))
              and (:role is null or u.role = :role)
            order by u.name, u.id""")
    Page<User> search(String q, Role role, Pageable page);
}
