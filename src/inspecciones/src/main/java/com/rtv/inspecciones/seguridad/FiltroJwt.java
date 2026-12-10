package com.rtv.inspecciones.seguridad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Enumeration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public final class FiltroJwt extends OncePerRequestFilter {
    private static final String RUTA = "/api/v1/inspecciones";
    private static final Pattern DETALLE = Pattern.compile(RUTA + "/[^/]+/?");
    private static final Pattern ID_SOLICITUD_VALIDO = Pattern.compile("[!-~]{1,128}");
    private static final String CABECERA_ID = "X-Request-Id";
    private static final String BEARER = "Bearer ";

    private final ObjectMapper mapper;
    private final ValidadorJwt validador;

    public FiltroJwt(ObjectMapper mapper, @Value("${JWT_SECRET}") String secreto,
                     @Value("${JWT_ISSUER}") String emisor) {
        this.mapper = mapper;
        this.validador = new ValidadorJwt(secreto, emisor, mapper, Clock.systemUTC());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest solicitud, HttpServletResponse respuesta,
                                    FilterChain cadena) throws ServletException, IOException {
        String ruta = UrlPathHelper.defaultInstance.getPathWithinApplication(solicitud);
        if (!ruta.equals(RUTA) && !ruta.startsWith(RUTA + "/")) {
            cadena.doFilter(solicitud, respuesta);
            return;
        }

        Set<String> permisos;
        try {
            permisos = validador.permisos(token(solicitud));
        } catch (ValidadorJwt.TokenInvalido ex) {
            respuesta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            error(solicitud, respuesta, 401, "CREDENCIAL_INVALIDA", "El token está ausente o no es válido.");
            return;
        }

        String permiso = permisoRequerido(solicitud.getMethod(), ruta);
        if (permiso == null || !permisos.contains(permiso)) {
            error(solicitud, respuesta, 403, "PERMISO_INSUFICIENTE",
                    "El usuario no tiene permiso para esta operación.");
            return;
        }

        cadena.doFilter(solicitud, respuesta);
    }

    private static String permisoRequerido(String metodo, String ruta) {
        boolean coleccion = ruta.equals(RUTA) || ruta.equals(RUTA + "/");
        return switch (metodo) {
            case "POST" -> coleccion ? "inspecciones:crear" : null;
            case "GET", "HEAD" -> DETALLE.matcher(ruta).matches() ? "inspecciones:consultar" : null;
            case "PATCH" -> DETALLE.matcher(ruta).matches() ? "inspecciones:actualizar" : null;
            default -> null;
        };
    }

    private static String token(HttpServletRequest solicitud) throws ValidadorJwt.TokenInvalido {
        Enumeration<String> valores = solicitud.getHeaders(HttpHeaders.AUTHORIZATION);
        if (valores == null || !valores.hasMoreElements()) {
            throw new ValidadorJwt.TokenInvalido();
        }
        String cabecera = valores.nextElement();
        if (valores.hasMoreElements() || !cabecera.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw new ValidadorJwt.TokenInvalido();
        }
        return cabecera.substring(BEARER.length()).stripLeading();
    }

    private void error(HttpServletRequest solicitud, HttpServletResponse respuesta, int estado,
                       String codigo, String mensaje) throws IOException {
        String id = solicitud.getHeader(CABECERA_ID);
        if (id == null || !ID_SOLICITUD_VALIDO.matcher(id).matches()) {
            id = UUID.randomUUID().toString();
        }
        respuesta.setStatus(estado);
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        respuesta.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        mapper.writeValue(respuesta.getOutputStream(),
                Map.of("codigo", codigo, "mensaje", mensaje, "idSolicitud", id));
    }
}
