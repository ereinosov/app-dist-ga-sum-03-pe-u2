package com.rtv.inspecciones.dtos;

import java.util.UUID;

import com.rtv.inspecciones.models.EstadoInspeccion;

public record InspeccionResponse(
        UUID inspeccionId,
        Long turnoId,
        UUID autorizacionId,
        EstadoInspeccion estado) {

}
