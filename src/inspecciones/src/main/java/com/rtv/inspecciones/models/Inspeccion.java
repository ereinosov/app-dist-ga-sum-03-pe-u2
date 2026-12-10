package com.rtv.inspecciones.models;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

@Entity
@Table(name = "inspecciones")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@RequiredArgsConstructor
public class Inspeccion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "inspeccion_id", nullable = false, updatable = false)
    private UUID inspeccionId;

    @NonNull
    @Column(name = "turno_id", nullable = false, unique = true, updatable = false)
    private Long turnoId;

    @NonNull
    @Column(name = "autorizacion_id", nullable = false, updatable = false)
    private UUID autorizacionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoInspeccion estado = EstadoInspeccion.INICIADA;

    @NonNull
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128, updatable = false)
    private String idempotencyKey;

    public void cambiarEstado(EstadoInspeccion nuevoEstado) {
        this.estado = nuevoEstado;
    }
}
