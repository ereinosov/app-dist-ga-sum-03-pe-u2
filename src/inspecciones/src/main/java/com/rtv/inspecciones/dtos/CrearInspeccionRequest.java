package com.rtv.inspecciones.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CrearInspeccionRequest(
        @NotNull(message = "El turnoId es obligatorio") @Positive(message = "El turnoId debe ser mayor que cero") Long turnoId) {
}
