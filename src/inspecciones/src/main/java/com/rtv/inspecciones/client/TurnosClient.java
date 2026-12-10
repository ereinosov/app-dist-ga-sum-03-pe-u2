
package com.rtv.inspecciones.client;

import java.net.SocketTimeoutException;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.rtv.inspecciones.dtos.TurnoEstadoResponse;
import com.rtv.inspecciones.exception.InspeccionException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TurnosClient {

    private final RestClient turnosRestClient;

    public TurnoEstadoResponse consultarEstado(Long turnoId) {

        try {
            ResponseEntity<TurnoEstadoResponse> respuesta = turnosRestClient.get()
                    .uri("/turnos/{turnoId}/estado", turnoId)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(TurnoEstadoResponse.class);

            if (respuesta.getStatusCode() != HttpStatus.OK) {
                throw respuestaInvalida();
            }

            TurnoEstadoResponse turno = respuesta.getBody();

            validarRespuesta(turno, turnoId);

            return turno;

        } catch (RestClientResponseException e) {

            if (e.getStatusCode().value() == 404) {
                throw new InspeccionException(
                        HttpStatus.NOT_FOUND,
                        "TURNO_INEXISTENTE",
                        "El turno solicitado no existe");
            }

            throw respuestaInvalida();

        } catch (RestClientException e) {

            if (e.contains(SocketTimeoutException.class)) {
                throw new InspeccionException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "TURNOS_TIEMPO_AGOTADO",
                        "Se agotó el tiempo de espera del servicio de Turnos");
            }

            if (e instanceof ResourceAccessException) {
                throw new InspeccionException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "SERVICIO_NO_DISPONIBLE",
                        "No fue posible conectar con el servicio de Turnos");
            }

            throw respuestaInvalida();
        }
    }

    private void validarRespuesta(TurnoEstadoResponse turno,
            Long turnoId) {

        if (turno == null
                || !Objects.equals(turno.turnoId(), turnoId)
                || turno.pagoConfirmado() == null
                || turno.habilitado() == null
                || turno.yaAutorizado() == null) {

            throw respuestaInvalida();
        }

        if (turno.pagoConfirmado()
                && turno.habilitado()
                && !turno.yaAutorizado()
                && turno.autorizacionId() == null) {

            throw respuestaInvalida();
        }
    }

    private InspeccionException respuestaInvalida() {

        return new InspeccionException(
                HttpStatus.BAD_GATEWAY,
                "RESPUESTA_TURNOS_INVALIDA",
                "El servicio de Turnos devolvió una respuesta inválida");
    }
}
