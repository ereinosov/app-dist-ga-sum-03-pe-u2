package com.rtv.inspecciones.dtos;

public record ErrorResponse(

        String codigo,
        String mensaje,
        String idSolicitud

) {
}
