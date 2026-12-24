package com.emersondev.infrastructure.web.controller;

import com.emersondev.domain.exception.EmailYaRegistradoException;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.web.dto.request.LoginRequest;
import com.emersondev.infrastructure.web.dto.request.RegisterRequest;
import com.emersondev.infrastructure.web.dto.request.UpdateUserRequest;
import com.emersondev.infrastructure.web.dto.response.AuthResponse;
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
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final UsuarioRepository usuarioRepository;
  private final JwtService jwtService;
  private final PasswordEncoder passwordEncoder;

  // POST: /api/auth/login
  @PostMapping("/login")
  public ResponseEntity<AuthResponse> login(
          @Valid @RequestBody LoginRequest request) {

    String email = normalizeEmail(request.getEmail());
    log.info("Intento de login: {}", email);

    Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(email, request.getPassword()));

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

    String email = normalizeEmail(request.getEmail());
    log.info("Registrando usuario: {}", email);

    if (usuarioRepository.existsByEmail(email)) {
      throw new EmailYaRegistradoException(email);
    }

    boolean isAdminCaller = authentication != null
            && authentication.isAuthenticated()
            && authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

    String rolAsignado = (isAdminCaller && request.getRol() != null && !request.getRol().isBlank())
            ? request.getRol()
            : "VENDOR";

    Usuario usuario = new Usuario();
    usuario.setNombre(request.getNombre().trim());
    usuario.setEmail(email);
    usuario.setPassword(passwordEncoder.encode(request.getPassword()));
    usuario.setRol(rolAsignado);
    usuario.setActivo(true);
    usuario.setCreatedAt(LocalDateTime.now());

    Usuario creado = usuarioRepository.save(usuario);

    UserDetails userDetails = User.withUsername(creado.getEmail())
            .password(creado.getPassword())
            .authorities("ROLE_" + creado.getRol())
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
  public ResponseEntity<List<Map<String, String>>> getLoginUsers() {
    List<Usuario> usuarios = usuarioRepository.findAllActivos();

    List<Map<String, String>> response = usuarios.stream()
            .map(u -> {
              Map<String, String> item = new LinkedHashMap<>();
              item.put("id", u.getId() != null ? u.getId().toString() : "");
              item.put("nombre", u.getNombre() != null ? u.getNombre() : "");
              item.put("email", u.getEmail() != null ? u.getEmail() : "");
              item.put("rol", u.getRol() != null ? u.getRol() : "");
              return item;
            })
            .toList();

    return ResponseEntity.ok(response);
  }

  // PUT: /api/auth/users/{id} (solo ADMIN)
  @PutMapping("/users/{id}")
  @Transactional
  public ResponseEntity<Map<String, String>> updateUser(
          @PathVariable UUID id,
          @Valid @RequestBody UpdateUserRequest request) {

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
      usuario.setRol(request.rol());
    }
    if (request.password() != null && !request.password().isBlank()) {
      usuario.setPassword(passwordEncoder.encode(request.password()));
    }

    usuarioRepository.save(usuario);
    return ResponseEntity.ok(Map.of("message", "Usuario actualizado correctamente"));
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
