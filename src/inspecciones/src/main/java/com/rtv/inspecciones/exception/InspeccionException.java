
package com.rtv.inspecciones.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public class InspeccionException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public InspeccionException(HttpStatus status,
            String codigo,
            String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }
}
