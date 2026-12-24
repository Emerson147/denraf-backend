package com.emersondev.security;

import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserDetailsServiceImpl — Carga de usuarios y estado activo")
class UserDetailsServiceImplTest {

  @Mock
  private UsuarioRepository usuarioRepository;

  @InjectMocks
  private UserDetailsServiceImpl userDetailsService;

  @Test
  @DisplayName("Usuario activo se carga habilitado con su rol normalizado")
  void loadUserByUsername_activeUserIsEnabled() {
    Usuario usuario = new Usuario(
            UUID.randomUUID(), "Ana", "ana@denraf.pe", "hash", "ADMIN", true, null);
    when(usuarioRepository.findByEmail("ana@denraf.pe")).thenReturn(Optional.of(usuario));

    UserDetails details = userDetailsService.loadUserByUsername("  ANA@denraf.pe ");

    assertThat(details.getUsername()).isEqualTo("ana@denraf.pe");
    assertThat(details.isEnabled()).isTrue();
    assertThat(details.getAuthorities())
            .extracting("authority")
            .containsExactly("ROLE_ADMIN");
  }

  @Test
  @DisplayName("Usuario inhabilitado (activo=false) se carga deshabilitado para bloquear login y JWT")
  void loadUserByUsername_inactiveUserIsDisabled() {
    Usuario inactivo = new Usuario(
            UUID.randomUUID(), "Luis", "luis@denraf.pe", "hash", "VENDOR", false, null);
    when(usuarioRepository.findByEmail("luis@denraf.pe")).thenReturn(Optional.of(inactivo));

    UserDetails details = userDetailsService.loadUserByUsername("luis@denraf.pe");

    assertThat(details.isEnabled()).isFalse();
  }

  @Test
  @DisplayName("Usuario inexistente lanza UsernameNotFoundException")
  void loadUserByUsername_missingUserThrows() {
    when(usuarioRepository.findByEmail("nadie@denraf.pe")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nadie@denraf.pe"))
            .isInstanceOf(UsernameNotFoundException.class);
  }
}
