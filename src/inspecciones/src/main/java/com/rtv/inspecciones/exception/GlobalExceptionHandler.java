package com.rtv.inspecciones.exception;

import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLTransientConnectionException;
import java.util.UUID;

import org.hibernate.exception.JDBCConnectionException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.rtv.inspecciones.controllers.InspeccionController;
import com.rtv.inspecciones.dtos.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice(assignableTypes = InspeccionController.class)
public class GlobalExceptionHandler {

    // 1. Excepciones de negocio y comunicación HTTP
    @ExceptionHandler(InspeccionException.class)
    public ResponseEntity<ErrorResponse> manejarInspeccionException(
            InspeccionException e,
            HttpServletRequest request) {

        return construirRespuesta(
                e.getStatus(),
                e.getCodigo(),
                e.getMessage(),
                request);
    }

    // 2. Cuerpo JSON inválido o ausente
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> manejarJsonInvalido(
            HttpMessageNotReadableException e,
            HttpServletRequest request) {

        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "SOLICITUD_INVALIDA",
                "El cuerpo de la solicitud no contiene un JSON válido",
                request);
    }

    // 3. Errores de Bean Validation
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> manejarValidacion(
            MethodArgumentNotValidException e,
            HttpServletRequest request) {

        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "SOLICITUD_INVALIDA",
                "Los datos de la solicitud no son válidos",
                request);
    }

    // 4. Errores de persistencia y transacciones
    @ExceptionHandler({
            DataAccessException.class,
            TransactionException.class
    })
    public ResponseEntity<ErrorResponse> manejarPersistencia(
            Exception e,
            HttpServletRequest request) throws Exception {

        if (esFalloConexion(e)) {

            log.error("Error de conexión con PostgreSQL", e);

            return construirRespuesta(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICIO_NO_DISPONIBLE",
                    "La base de datos no está disponible",
                    request);
        }

        return manejarErrorInterno(e, request);
    }

    // 5. Errores inesperados
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> manejarErrorInterno(
            Exception e,
            HttpServletRequest request) throws Exception {

        // Conservar el tratamiento de errores propios de Spring MVC
        if (e instanceof org.springframework.web.ErrorResponse) {
            throw e;
        }

        log.error("Error interno del microservicio", e);

        return construirRespuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERROR_INTERNO",
                "Ocurrió un error interno en el microservicio",
                request);
    }

    // Detectar fallos de conexión con PostgreSQL
    private boolean esFalloConexion(Throwable error) {

        Throwable causa = error;

        while (causa != null) {

            if (causa instanceof DataAccessResourceFailureException
                    || causa instanceof JDBCConnectionException
                    || causa instanceof SQLTransientConnectionException
                    || causa instanceof SQLNonTransientConnectionException) {

                return true;
            }

            if (causa instanceof SQLException sql) {

                String estado = sql.getSQLState();

                if (estado != null
                        && (estado.startsWith("08")
                                || estado.equals("57P01"))) {

                    return true;
                }
            }

            causa = causa.getCause();
        }

        return false;
    }

    private ResponseEntity<ErrorResponse> construirRespuesta(
            HttpStatus status,
            String codigo,
            String mensaje,
            HttpServletRequest request) {

        ErrorResponse error = new ErrorResponse(
                codigo,
                mensaje,
                obtenerIdSolicitud(request));

        return ResponseEntity.status(status).body(error);
    }

    private String obtenerIdSolicitud(HttpServletRequest request) {

        String idSolicitud = request.getHeader("X-Request-Id");

        if (idSolicitud == null || idSolicitud.isBlank()) {
            return UUID.randomUUID().toString();
        }

        return idSolicitud;
    }
}
