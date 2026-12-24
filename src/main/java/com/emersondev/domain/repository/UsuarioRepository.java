package com.emersondev.domain.repository;

import com.emersondev.domain.model.Usuario;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository {

  Usuario save(Usuario usuario);

  Optional<Usuario> findByEmail(String email);

  boolean existsByEmail(String email);

  List<Usuario> findAll();

  List<Usuario> findAllActivos();

  Optional<Usuario> findById(UUID id);

  boolean existsById(UUID id);
}
