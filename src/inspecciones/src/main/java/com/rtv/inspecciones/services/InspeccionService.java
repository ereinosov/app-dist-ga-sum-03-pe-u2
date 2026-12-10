
package com.rtv.inspecciones.services;

import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.rtv.inspecciones.client.TurnosClient;
import com.rtv.inspecciones.dtos.CrearInspeccionRequest;
import com.rtv.inspecciones.dtos.InspeccionResponse;
import com.rtv.inspecciones.dtos.TurnoEstadoResponse;
import com.rtv.inspecciones.exception.InspeccionException;
import com.rtv.inspecciones.models.EstadoInspeccion;
import com.rtv.inspecciones.models.Inspeccion;
import com.rtv.inspecciones.repositories.IInspeccionRepository;
import org.springframework.transaction.annotation.Transactional;
import com.rtv.inspecciones.dtos.ActualizarEstadoRequest;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class InspeccionService {

    private final IInspeccionRepository inspeccionRepository;
    private final TurnosClient turnosClient;

    public record ResultadoCreacion(
            InspeccionResponse inspeccion,
            boolean creada) {
    }

    public ResultadoCreacion crear(
            CrearInspeccionRequest request,
            String idempotencyKey) {

        Long turnoId = request.turnoId();

        // 1. Comprobar idempotencia
        Optional<Inspeccion> existente = inspeccionRepository
                .findByIdempotencyKey(idempotencyKey);

        if (existente.isPresent()) {
            return resolverIdempotencia(existente.get(), turnoId);
        }

        // 2. Verificar que el turno no tenga otra inspección
        if (inspeccionRepository.existsByTurnoId(turnoId)) {

            Optional<Inspeccion> concurrente = inspeccionRepository
                    .findByIdempotencyKey(idempotencyKey);

            if (concurrente.isPresent()) {
                return resolverIdempotencia(concurrente.get(), turnoId);
            }

            throw turnoYaAutorizado();
        }

        // 3. Consultar el servicio externo
        TurnoEstadoResponse turno = turnosClient.consultarEstado(turnoId);

        // 4. Validar reglas de negocio
        validarTurno(turno);

        // 5. Crear la entidad
        Inspeccion inspeccion = new Inspeccion(
                turnoId,
                turno.autorizacionId(),
                idempotencyKey);

        // 6. Guardar y controlar conflictos concurrentes
        try {

            Inspeccion guardada = inspeccionRepository
                    .saveAndFlush(inspeccion);

            return new ResultadoCreacion(
                    convertirRespuesta(guardada),
                    true);

        } catch (DataIntegrityViolationException e) {

            Optional<Inspeccion> concurrente = inspeccionRepository
                    .findByIdempotencyKey(idempotencyKey);

            if (concurrente.isPresent()) {
                return resolverIdempotencia(concurrente.get(), turnoId);
            }

            if (inspeccionRepository.existsByTurnoId(turnoId)) {
                throw turnoYaAutorizado();
            }

            throw e;
        }
    }

    public InspeccionResponse consultar(UUID inspeccionId) {

        Inspeccion inspeccion = inspeccionRepository
                .findById(inspeccionId)
                .orElseThrow(() -> new InspeccionException(
                        HttpStatus.NOT_FOUND,
                        "INSPECCION_INEXISTENTE",
                        "La inspección solicitada no existe"));

        return convertirRespuesta(inspeccion);
    }

    private void validarTurno(TurnoEstadoResponse turno) {

        if (!turno.pagoConfirmado()) {
            throw new InspeccionException(
                    HttpStatus.CONFLICT,
                    "PAGO_NO_CONFIRMADO",
                    "El pago del turno no está confirmado");
        }

        if (!turno.habilitado()) {
            throw new InspeccionException(
                    HttpStatus.CONFLICT,
                    "TURNO_NO_HABILITADO",
                    "El turno no está habilitado");
        }

        if (turno.yaAutorizado()) {
            throw turnoYaAutorizado();
        }
    }

    private ResultadoCreacion resolverIdempotencia(
            Inspeccion inspeccion,
            Long turnoId) {

        if (!inspeccion.getTurnoId().equals(turnoId)) {
            throw new InspeccionException(
                    HttpStatus.CONFLICT,
                    "CLAVE_REUTILIZADA",
                    "La clave de idempotencia pertenece a otra solicitud");
        }

        InspeccionResponse respuestaOriginal = new InspeccionResponse(
                inspeccion.getInspeccionId(),
                inspeccion.getTurnoId(),
                inspeccion.getAutorizacionId(),
                EstadoInspeccion.INICIADA);

        return new ResultadoCreacion(
                respuestaOriginal,
                false);
    }

    private InspeccionResponse convertirRespuesta(
            Inspeccion inspeccion) {

        return new InspeccionResponse(
                inspeccion.getInspeccionId(),
                inspeccion.getTurnoId(),
                inspeccion.getAutorizacionId(),
                inspeccion.getEstado());
    }

    private InspeccionException turnoYaAutorizado() {

        return new InspeccionException(
                HttpStatus.CONFLICT,
                "TURNO_YA_AUTORIZADO",
                "El turno ya tiene una autorización de inspección");
    }

    private boolean esTransicionValida(
            EstadoInspeccion estadoActual,
            EstadoInspeccion nuevoEstado) {

        return switch (estadoActual) {

            case INICIADA ->
                nuevoEstado == EstadoInspeccion.EN_EJECUCION;

            case EN_EJECUCION ->
                nuevoEstado == EstadoInspeccion.FINALIZADA;

            case FINALIZADA -> false;
        };
    }

    @Transactional
    public InspeccionResponse actualizarEstado(
            UUID inspeccionId,
            ActualizarEstadoRequest request) {

        // 1. Buscar y bloquear la inspección
        Inspeccion inspeccion = inspeccionRepository
                .findByIdForUpdate(inspeccionId)
                .orElseThrow(() -> new InspeccionException(
                        HttpStatus.NOT_FOUND,
                        "INSPECCION_INEXISTENTE",
                        "La inspección solicitada no existe"));

        // 2. Obtener los estados
        EstadoInspeccion estadoActual = inspeccion.getEstado();
        EstadoInspeccion nuevoEstado = request.estado();

        // 3. Validar la transición
        if (!esTransicionValida(estadoActual, nuevoEstado)) {

            throw new InspeccionException(
                    HttpStatus.CONFLICT,
                    "TRANSICION_INVALIDA",
                    "No se permite cambiar de "
                            + estadoActual + " a " + nuevoEstado);
        }

        // 4. Actualizar el estado
        inspeccion.cambiarEstado(nuevoEstado);

        // 5. Construir la respuesta
        return convertirRespuesta(inspeccion);
    }

}
