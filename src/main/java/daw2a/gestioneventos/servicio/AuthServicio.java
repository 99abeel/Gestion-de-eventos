package daw2a.gestioneventos.servicio;

import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.dto.*;
import daw2a.gestioneventos.exception.UsuarioDuplicadoException;
import daw2a.gestioneventos.repo.UsuarioRepo;
import daw2a.gestioneventos.seguridad.JwtService;
import daw2a.gestioneventos.seguridad.TokenBlacklistService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServicio {

    private final UsuarioRepo usuarioRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;

    public AuthServicio(UsuarioRepo usuarioRepo,
                        PasswordEncoder passwordEncoder,
                        AuthenticationManager authenticationManager,
                        JwtService jwtService,
                        TokenBlacklistService tokenBlacklistService) {
        this.usuarioRepo = usuarioRepo;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    public UsuarioResponseDTO register(RegisterRequestDTO dto) {
        if (usuarioRepo.existsByUsername(dto.getUsername())) {
            throw new UsuarioDuplicadoException("Ya existe un usuario con username=" + dto.getUsername());
        }
        if (usuarioRepo.existsByEmail(dto.getEmail())) {
            throw new UsuarioDuplicadoException("Ya existe un usuario con email=" + dto.getEmail());
        }

        Rol rol = dto.getRol() != null ? dto.getRol() : Rol.PARTICIPANTE;

        Usuario usuario = Usuario.builder()
                .username(dto.getUsername())
                .email(dto.getEmail())
                .password(passwordEncoder.encode(dto.getPassword()))
                .rol(rol)
                .build();

        Usuario guardado = usuarioRepo.save(usuario);
        return UsuarioResponseDTO.fromEntity(guardado);
    }

    public AuthResponseDTO login(LoginRequestDTO dto) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.getUsername(), dto.getPassword())
        );

        Usuario usuario = usuarioRepo.findByUsername(dto.getUsername())
                .or(() -> usuarioRepo.findByEmail(dto.getUsername()))
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        String token = jwtService.generarToken(usuario);
        return new AuthResponseDTO(token, "Bearer", UsuarioResponseDTO.fromEntity(usuario));
    }

    public UsuarioResponseDTO me(String username) {
        Usuario usuario = usuarioRepo.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + username));
        return UsuarioResponseDTO.fromEntity(usuario);
    }

    public LogoutResponseDTO logout(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtService.esValido(token)) {
                tokenBlacklistService.revocar(
                        jwtService.extraerJti(token),
                        jwtService.extraerExpiracion(token)
                );
            }
        }
        return new LogoutResponseDTO("Sesión cerrada correctamente");
    }
}
