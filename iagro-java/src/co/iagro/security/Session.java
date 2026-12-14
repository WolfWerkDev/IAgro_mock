package co.iagro.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Sesión autenticada. El token tiene la estructura de un JWT (encabezado.carga.firma)
 * pero la firma es simulada: en la versión final lo emite Spring Security.
 */
public record Session(User user, String token, long issuedAt, long expiresAt) {

    private static String b64u(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    static Session create(User u, long nowMs) {
        long iat = nowMs / 1000;
        long exp = iat + 3600;
        String payload = "{\"sub\":\"" + u.email() + "\",\"role\":\"" + u.role().label()
                + "\",\"iat\":" + iat + ",\"exp\":" + exp + "}";
        String token = b64u("{\"alg\":\"HS256\",\"typ\":\"JWT\"}") + "." + b64u(payload) + ".firma-simulada";
        return new Session(u, token, iat, exp);
    }

    /** Carga útil del token ya decodificada (JSON). */
    public String payloadJson() {
        String part = token.split("\\.")[1];
        return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
    }

    public boolean isExpired(long nowMs) {
        return nowMs / 1000 >= expiresAt;
    }
}
