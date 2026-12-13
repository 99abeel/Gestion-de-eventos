package daw2a.gestioneventos.seguridad;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {

    private final Map<String, Instant> revocados = new ConcurrentHashMap<>();

    public void revocar(String jti, Instant expiracion) {
        if (jti == null || expiracion == null) {
            return;
        }
        limpiarExpirados();
        revocados.put(jti, expiracion);
    }

    public boolean estaRevocado(String jti) {
        if (jti == null) {
            return false;
        }
        Instant expiracion = revocados.get(jti);
        if (expiracion == null) {
            return false;
        }
        if (expiracion.isBefore(Instant.now())) {
            revocados.remove(jti);
            return false;
        }
        return true;
    }

    private void limpiarExpirados() {
        Instant ahora = Instant.now();
        revocados.entrySet().removeIf(entry -> entry.getValue().isBefore(ahora));
    }
}
