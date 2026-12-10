package com.rtv.inspecciones.seguridad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

final class ValidadorJwt {
    private static final String HMAC = "HmacSHA256";
    private static final int LONGITUD_MAXIMA_TOKEN = 8192;
    private static final Pattern BASE64URL = Pattern.compile("[A-Za-z0-9_-]+");
    private static final Base64.Decoder DECODIFICADOR = Base64.getUrlDecoder();
    private static final Base64.Encoder CODIFICADOR = Base64.getUrlEncoder().withoutPadding();

    private final SecretKeySpec clave;
    private final String emisor;
    private final ObjectReader lector;
    private final Clock reloj;

    ValidadorJwt(String secreto, String emisor, ObjectMapper mapper, Clock reloj) {
        if (secreto.isBlank() || secreto.length() < 32 || emisor.isBlank()) {
            throw new IllegalArgumentException("Configura JWT_SECRET (mínimo 32 caracteres) y JWT_ISSUER.");
        }
        this.clave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), HMAC);
        this.emisor = emisor;
        this.lector = mapper.reader()
                .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.reloj = reloj;
    }

    Set<String> permisos(String token) throws TokenInvalido {
        if (token.length() > LONGITUD_MAXIMA_TOKEN) {
            throw new TokenInvalido();
        }

        String[] partes = token.split("\\.", -1);
        if (partes.length != 3) {
            throw new TokenInvalido();
        }

        try {
            byte[] firma = decodificar(partes[2]);
            byte[] esperado = firmar(partes[0] + "." + partes[1]);
            if (!MessageDigest.isEqual(esperado, firma)) {
                throw new TokenInvalido();
            }

            JsonNode cabecera = leerObjeto(partes[0]);
            if (!"HS256".equals(cabecera.path("alg").textValue())
                    || cabecera.has("crit") || cabecera.has("b64")) {
                throw new TokenInvalido();
            }

            JsonNode datos = leerObjeto(partes[1]);
            String sujeto = datos.path("sub").textValue();
            long ahora = reloj.instant().getEpochSecond();
            long emision = fecha(datos.path("iat"));
            long vencimiento = fecha(datos.path("exp"));
            if (sujeto == null || sujeto.isBlank() || !emisor.equals(datos.path("iss").textValue())
                    || emision > ahora || vencimiento <= ahora || vencimiento <= emision
                    || (datos.has("nbf") && fecha(datos.path("nbf")) > ahora)) {
                throw new TokenInvalido();
            }

            JsonNode permisos = datos.path("permisos");
            if (!permisos.isArray()) {
                throw new TokenInvalido();
            }
            Set<String> resultado = new HashSet<>();
            for (JsonNode permiso : permisos) {
                if (!permiso.isTextual() || permiso.textValue().isBlank()) {
                    throw new TokenInvalido();
                }
                resultado.add(permiso.textValue());
            }
            return resultado;
        } catch (IOException | IllegalArgumentException ex) {
            throw new TokenInvalido();
        }
    }

    private JsonNode leerObjeto(String parte) throws IOException, TokenInvalido {
        JsonNode objeto = lector.readTree(decodificar(parte));
        if (objeto == null || !objeto.isObject()) {
            throw new TokenInvalido();
        }
        return objeto;
    }

    private static byte[] decodificar(String parte) throws TokenInvalido {
        if (!BASE64URL.matcher(parte).matches()) {
            throw new TokenInvalido();
        }
        byte[] bytes = DECODIFICADOR.decode(parte);
        if (!CODIFICADOR.encodeToString(bytes).equals(parte)) {
            throw new TokenInvalido();
        }
        return bytes;
    }

    private byte[] firmar(String contenido) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(clave);
            return mac.doFinal(contenido.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("No se pudo inicializar HS256.", ex);
        }
    }

    private static long fecha(JsonNode nodo) throws TokenInvalido {
        if (!nodo.isIntegralNumber() || !nodo.canConvertToLong() || nodo.longValue() < 0) {
            throw new TokenInvalido();
        }
        return nodo.longValue();
    }

    static final class TokenInvalido extends Exception {
    }
}
