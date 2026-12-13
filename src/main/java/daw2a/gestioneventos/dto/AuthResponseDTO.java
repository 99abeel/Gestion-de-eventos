package daw2a.gestioneventos.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AuthResponseDTO {
    private final String token;
    private final String type;
    private final UsuarioResponseDTO usuario;
}
