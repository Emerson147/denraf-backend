package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.persistence.mapper.UsuarioMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UsuarioRepositoryAdapter implements UsuarioRepository {

  private final UsuarioJpaRepository jpaRepository;
  private final UsuarioMapper mapper;

  @Override
  public Usuario save(Usuario usuario) {
    return mapper.toDomain(
            jpaRepository.save(mapper.toEntity(usuario)));
  }

  @Override
  public Optional<Usuario> findByEmail(String email) {
    return jpaRepository.findByEmail(email)
            .map(mapper::toDomain);
  }

  @Override
  public boolean existsByEmail(String email) {
    return jpaRepository.existsByEmail(email);
  }

  @Override
  public List<Usuario> findAll() {
    return jpaRepository.findAll().stream()
            .map(mapper::toDomain)
            .toList();
  }

  @Override
  public List<Usuario> findAllActivos() {
    return jpaRepository.findByActivoTrue().stream()
            .map(mapper::toDomain)
            .toList();
  }

  @Override
  public Optional<Usuario> findById(UUID id) {
    return jpaRepository.findById(id)
            .map(mapper::toDomain);
  }

  @Override
  public boolean existsById(UUID id) {
    return jpaRepository.existsById(id);
  }
}
