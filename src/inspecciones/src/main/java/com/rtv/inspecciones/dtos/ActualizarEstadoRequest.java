package com.rtv.inspecciones.dtos;

import com.rtv.inspecciones.models.EstadoInspeccion;

import jakarta.validation.constraints.NotNull;

public record ActualizarEstadoRequest(
        @NotNull(message = "El estado es obligatorio") EstadoInspeccion estado) {

}
