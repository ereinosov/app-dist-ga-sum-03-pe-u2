package com.rtv.inspecciones.repositories;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rtv.inspecciones.models.Inspeccion;

public interface IInspeccionRepository extends JpaRepository<Inspeccion, UUID> {

    Optional<Inspeccion> findByIdempotencyKey(String idempotencyKey);

    boolean existsByTurnoId(Long turnoId);

}
