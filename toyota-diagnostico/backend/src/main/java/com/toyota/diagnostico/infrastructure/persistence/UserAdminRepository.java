package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

/** Consultas de administración de usuarios (listados con filtros y comprobaciones de unicidad). */
public interface UserAdminRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);
}
