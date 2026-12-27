package org.springframework.samples.petclinic.vets.model;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminAccountRepository extends JpaRepository<AdminAccount, Integer> {

    Optional<AdminAccount> findByUsername(String username);

    boolean existsByUsername(String username);
}
