package com.rtv.inspecciones.dtos;

import java.util.UUID;

public record TurnoEstadoResponse(
                Long turnoId,
                Boolean pagoConfirmado,
                Boolean habilitado,
                Boolean yaAutorizado,
                UUID autorizacionId) {
}
