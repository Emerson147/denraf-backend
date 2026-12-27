package com.emersondev.infrastructure.web.controller;

import com.emersondev.domain.exception.EmailYaRegistradoException;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.RolUsuario;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.web.dto.request.LoginRequest;
import com.emersondev.infrastructure.web.dto.request.RegisterRequest;
import com.emersondev.infrastructure.web.dto.request.UpdateUserRequest;
import com.emersondev.infrastructure.web.dto.response.AuthResponse;
import com.emersondev.infrastructure.web.dto.response.UserSummaryResponse;
import com.emersondev.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final AuthenticationManager authenticationManager;
  private final UsuarioRepository usuarioRepository;
  private final JwtService jwtService;
  private final PasswordEncoder passwordEncoder;

  // POST: /api/auth/login
  @PostMapping("/login")
  public ResponseEntity<AuthResponse> login(
          @Valid @RequestBody LoginRequest request) {

    String email = normalizeEmail(request.email());
    log.info("Intento de login: {}", email);

    Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(email, request.password()));

    UserDetails userDetails = (UserDetails) authentication.getPrincipal();

    Usuario usuario = usuarioRepository
            .findByEmail(userDetails.getUsername())
            .orElseThrow(() -> new UsuarioNotFoundException(userDetails.getUsername()));

    String token = jwtService.generateToken(userDetails, usuario.getRol());
    log.info("Login exitoso: {}", usuario.getEmail());

    return ResponseEntity.ok(new AuthResponse(
            token,
            usuario.getId() != null ? usuario.getId().toString() : null,
            usuario.getEmail(),
            usuario.getNombre(),
            usuario.getRol(),
            jwtService.getExpiration()));
  }

  // POST: /api/auth/register
  @PostMapping("/register")
  @Transactional
  public ResponseEntity<AuthResponse> register(
          @Valid @RequestBody RegisterRequest request,
          Authentication authentication) {

    String email = normalizeEmail(request.email());
    log.info("Registrando usuario: {}", email);

    if (usuarioRepository.existsByEmail(email)) {
      throw new EmailYaRegistradoException(email);
    }

    boolean isAdminCaller = authentication != null
            && authentication.isAuthenticated()
            && authentication.getAuthorities().stream()
            .anyMatch(a -> RolUsuario.ADMIN.authority().equals(a.getAuthority()));

    RolUsuario rolAsignado = isAdminCaller
            ? RolUsuario.fromString(request.rol()).orElse(RolUsuario.VENDOR)
            : RolUsuario.VENDOR;

    Usuario usuario = new Usuario();
    usuario.setNombre(request.nombre().trim());
    usuario.setEmail(email);
    usuario.setPassword(passwordEncoder.encode(request.password()));
    usuario.setRol(rolAsignado.name());
    usuario.setActivo(true);
    usuario.setCreatedAt(LocalDateTime.now(ZONA_PERU));

    Usuario creado = usuarioRepository.save(usuario);

    UserDetails userDetails = User.withUsername(creado.getEmail())
            .password(creado.getPassword())
            .authorities(rolAsignado.authority())
            .build();

    String token = jwtService.generateToken(userDetails, creado.getRol());
    log.info("Usuario registrado: {} con rol {}", creado.getEmail(), creado.getRol());

    return ResponseEntity.status(HttpStatus.CREATED)
            .body(new AuthResponse(
                    token,
                    creado.getId() != null ? creado.getId().toString() : null,
                    creado.getEmail(),
                    creado.getNombre(),
                    creado.getRol(),
                    jwtService.getExpiration()));
  }

  // GET: /api/auth/users (solo ADMIN)
  @GetMapping("/users")
  public ResponseEntity<List<UserSummaryResponse>> getLoginUsers(
          @RequestParam(defaultValue = "false") boolean includeInactive) {
    List<Usuario> fuente = includeInactive
            ? usuarioRepository.findAll()
            : usuarioRepository.findAllActivos();

    List<UserSummaryResponse> response = fuente.stream()
            .sorted(Comparator.comparing(Usuario::isActivo).reversed()
                    .thenComparing(u -> u.getNombre() != null ? u.getNombre().toLowerCase(Locale.ROOT) : ""))
            .map(u -> new UserSummaryResponse(
                    u.getId() != null ? u.getId().toString() : "",
                    u.getNombre() != null ? u.getNombre() : "",
                    u.getEmail() != null ? u.getEmail() : "",
                    u.getRol() != null ? u.getRol() : "",
                    u.isActivo(),
                    u.getCreatedAt()))
            .toList();

    return ResponseEntity.ok(response);
  }

  // PUT: /api/auth/users/{id} (solo ADMIN)
  @PutMapping("/users/{id}")
  @Transactional
  public ResponseEntity<Map<String, String>> updateUser(
          @PathVariable UUID id,
          @Valid @RequestBody UpdateUserRequest request,
          @AuthenticationPrincipal UserDetails userDetails) {

    Usuario usuario = usuarioRepository.findById(id)
            .orElseThrow(() -> new UsuarioNotFoundException(id.toString()));

    if (request.nombre() != null && !request.nombre().isBlank()) {
      usuario.setNombre(request.nombre().trim());
    }
    if (request.email() != null && !request.email().isBlank()) {
      String nuevoEmail = normalizeEmail(request.email());
      if (!nuevoEmail.equalsIgnoreCase(usuario.getEmail())
              && usuarioRepository.existsByEmail(nuevoEmail)) {
        throw new EmailYaRegistradoException(nuevoEmail);
      }
      usuario.setEmail(nuevoEmail);
    }
    if (request.rol() != null && !request.rol().isBlank()) {
      RolUsuario rol = RolUsuario.fromString(request.rol())
              .orElseThrow(() -> new IllegalArgumentException("El rol debe ser ADMIN o VENDOR"));
      if (userDetails != null
              && userDetails.getUsername().equalsIgnoreCase(usuario.getEmail())
              && rol != RolUsuario.ADMIN) {
        throw new IllegalStateException("No puedes degradar tu propio rol de administrador");
      }
      usuario.setRol(rol.name());
    }
    if (request.password() != null && !request.password().isBlank()) {
      usuario.setPassword(passwordEncoder.encode(request.password()));
    }

    usuarioRepository.save(usuario);
    return ResponseEntity.ok(Map.of("message", "Usuario actualizado correctamente"));
  }

  // PATCH: /api/auth/users/{id}/reactivate (solo ADMIN)
  @PatchMapping("/users/{id}/reactivate")
  @Transactional
  public ResponseEntity<Map<String, String>> reactivateUser(@PathVariable UUID id) {
    Usuario usuario = usuarioRepository.findById(id)
            .orElseThrow(() -> new UsuarioNotFoundException(id.toString()));

    usuario.setActivo(true);
    usuarioRepository.save(usuario);
    return ResponseEntity.ok(Map.of("message", "Usuario reactivado con exito"));
  }

  // DELETE: /api/auth/users/{id} (solo ADMIN)
  @DeleteMapping("/users/{id}")
  @Transactional
  public ResponseEntity<Map<String, String>> deleteUser(
          @PathVariable UUID id,
          @AuthenticationPrincipal UserDetails userDetails) {

    Usuario usuario = usuarioRepository.findById(id)
            .orElseThrow(() -> new UsuarioNotFoundException(id.toString()));

    if (userDetails != null && userDetails.getUsername().equalsIgnoreCase(usuario.getEmail())) {
      throw new IllegalStateException("No puedes inhabilitar tu propia cuenta");
    }

    usuario.setActivo(false);
    usuarioRepository.save(usuario);
    return ResponseEntity.ok(Map.of("message", "Usuario inhabilitado con exito"));
  }

  private String normalizeEmail(String email) {
    return email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
  }
}
