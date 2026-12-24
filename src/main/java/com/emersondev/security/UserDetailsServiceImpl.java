package com.emersondev.security;

import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

  private final UsuarioRepository usuarioRepository;

  @Override
  public UserDetails loadUserByUsername(String email)
          throws UsernameNotFoundException {

    String normalized = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
    Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(normalized);
    if (usuarioOpt.isEmpty() && email != null && !normalized.equals(email)) {
      usuarioOpt = usuarioRepository.findByEmail(email);
    }

    return usuarioOpt
            .map(usuario -> {
              log.debug("Usuario cargado para autenticacion: {}", usuario.getEmail());
              return User.withUsername(usuario.getEmail())
                      .password(usuario.getPassword())
                      .authorities("ROLE_" + usuario.getRol())
                      .disabled(!usuario.isActivo())
                      .build();
            })
            .orElseThrow(() -> {
              log.debug("Usuario no encontrado durante autenticacion: {}", normalized);
              return new UsernameNotFoundException(
                      "Usuario no encontrado: " + normalized);
            });
  }
}
