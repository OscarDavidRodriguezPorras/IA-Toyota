package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FeedbackRepository extends JpaRepository<Feedback, UUID> {
}
