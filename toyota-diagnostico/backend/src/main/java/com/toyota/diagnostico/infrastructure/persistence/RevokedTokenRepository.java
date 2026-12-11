package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, UUID> {
}
