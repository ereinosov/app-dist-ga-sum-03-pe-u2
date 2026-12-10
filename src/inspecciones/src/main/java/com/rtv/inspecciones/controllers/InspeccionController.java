package com.rtv.inspecciones.controllers;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.rtv.inspecciones.dtos.ActualizarEstadoRequest;
import com.rtv.inspecciones.dtos.CrearInspeccionRequest;
import com.rtv.inspecciones.dtos.InspeccionResponse;
import com.rtv.inspecciones.exception.InspeccionException;
import com.rtv.inspecciones.models.EstadoInspeccion;
import com.rtv.inspecciones.services.InspeccionService;
import com.rtv.inspecciones.services.InspeccionService.ResultadoCreacion;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/inspecciones")
@RequiredArgsConstructor
public class InspeccionController {

    private final InspeccionService inspeccionService;

    @PostMapping
    public ResponseEntity<InspeccionResponse> crear(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody JsonNode body) {

        validarIdempotencyKey(idempotencyKey);

        CrearInspeccionRequest request = validarCreacion(body);

        ResultadoCreacion resultado = inspeccionService.crear(request, idempotencyKey);

        HttpStatus status = resultado.creada()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity
                .status(status)
                .body(resultado.inspeccion());
    }

    @GetMapping("/{inspeccionId}")
    public ResponseEntity<InspeccionResponse> consultar(
            @PathVariable String inspeccionId) {

        UUID id = validarUuid(inspeccionId);

        return ResponseEntity.ok(
                inspeccionService.consultar(id));
    }

    @PatchMapping("/{inspeccionId}")
    public ResponseEntity<InspeccionResponse> actualizarEstado(
            @PathVariable String inspeccionId,
            @RequestBody JsonNode body) {

        UUID id = validarUuid(inspeccionId);

        ActualizarEstadoRequest request = validarActualizacion(body);

        return ResponseEntity.ok(
                inspeccionService.actualizarEstado(id, request));
    }

    private void validarIdempotencyKey(String key) {

        if (key == null
                || !key.matches("^[A-Za-z0-9._-]{1,128}$")) {

            throw solicitudInvalida(
                    "Idempotency-Key es obligatorio y debe tener "
                            + "entre 1 y 128 caracteres válidos");
        }
    }

    private CrearInspeccionRequest validarCreacion(JsonNode body) {

        if (body == null || !body.isObject()) {
            throw solicitudInvalida(
                    "El cuerpo debe ser un objeto JSON");
        }

        JsonNode turnoId = body.get("turnoId");

        if (turnoId == null
                || !turnoId.isIntegralNumber()
                || !turnoId.canConvertToLong()
                || turnoId.longValue() <= 0) {

            throw solicitudInvalida(
                    "turnoId debe ser un entero positivo");
        }

        return new CrearInspeccionRequest(turnoId.longValue());
    }

    private ActualizarEstadoRequest validarActualizacion(
            JsonNode body) {

        if (body == null || !body.isObject()) {
            throw solicitudInvalida(
                    "El cuerpo debe ser un objeto JSON");
        }

        JsonNode estado = body.get("estado");

        if (body.size() != 1
                || estado == null
                || !estado.isTextual()) {

            throw solicitudInvalida(
                    "El cuerpo debe contener únicamente el estado");
        }

        String valor = estado.asText();

        if (!"EN_EJECUCION".equals(valor)
                && !"FINALIZADA".equals(valor)) {

            throw solicitudInvalida(
                    "El estado debe ser EN_EJECUCION o FINALIZADA");
        }

        return new ActualizarEstadoRequest(
                EstadoInspeccion.valueOf(valor));
    }

    private UUID validarUuid(String valor) {

        try {

            UUID id = UUID.fromString(valor);

            if (!id.toString().equalsIgnoreCase(valor)) {
                throw new IllegalArgumentException();
            }

            return id;

        } catch (IllegalArgumentException e) {

            throw solicitudInvalida(
                    "inspeccionId debe tener formato UUID");
        }
    }

    private InspeccionException solicitudInvalida(String mensaje) {

        return new InspeccionException(
                HttpStatus.BAD_REQUEST,
                "SOLICITUD_INVALIDA",
                mensaje);
    }
}
