package com.rtv.inspecciones.repositories;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rtv.inspecciones.models.Inspeccion;
import jakarta.persistence.LockModeType;

public interface IInspeccionRepository extends JpaRepository<Inspeccion, UUID> {

    Optional<Inspeccion> findByIdempotencyKey(String idempotencyKey);

    boolean existsByTurnoId(Long turnoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inspeccion i WHERE i.inspeccionId = :id")
    Optional<Inspeccion> findByIdForUpdate(@Param("id") UUID inspeccionId);
}
