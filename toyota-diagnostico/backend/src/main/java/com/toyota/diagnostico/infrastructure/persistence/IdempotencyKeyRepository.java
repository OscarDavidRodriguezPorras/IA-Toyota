package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.IdempotencyKey;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyKeyRepository extends Repository<IdempotencyKey, UUID> {

    Optional<IdempotencyKey> findByUserIdAndKeyValue(UUID userId, String keyValue);

    /**
     * Inserta la clave si no existe. Con una solicitud concurrente que use la misma clave, PostgreSQL
     * espera a que la otra transacción termine y devuelve 0 filas si la clave ya quedó registrada.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO idempotency_keys (id, user_id, key_value, payload_hash) "
            + "VALUES (gen_random_uuid(), :userId, :keyValue, :hash) "
            + "ON CONFLICT (user_id, key_value) DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("userId") UUID userId, @Param("keyValue") String keyValue,
                       @Param("hash") String hash);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE idempotency_keys SET case_id = :caseId "
            + "WHERE user_id = :userId AND key_value = :keyValue", nativeQuery = true)
    int attachCase(@Param("userId") UUID userId, @Param("keyValue") String keyValue,
                   @Param("caseId") UUID caseId);
}
