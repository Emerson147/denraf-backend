package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.Cliente;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.infrastructure.persistence.entity.ClienteEntity;
import com.emersondev.infrastructure.persistence.mapper.ClienteMapper;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ClienteRepositoryAdapter implements ClienteRepository {

  private final ClienteJpaRepository jpaRepository;
  private final ClienteMapper mapper;

  @Override
  public Cliente save(Cliente cliente) {
    return mapper.toDomain(
            jpaRepository.save(mapper.toEntity(cliente)));
  }

  @Override
  public Optional<Cliente> findById(UUID id) {
    return jpaRepository.findById(id).map(mapper::toDomain);
  }

  @Override
  public Optional<Cliente> findByPhone(String phone) {
    return jpaRepository.findByPhone(phone).map(mapper::toDomain);
  }

  @Override
  public Optional<Cliente> findByNormalizedPhone(String normalizedDigits) {
    if (normalizedDigits == null || normalizedDigits.isBlank()) {
      return Optional.empty();
    }
    String clean = normalizedDigits.trim();
    String with51 = clean.length() == 9 && clean.startsWith("9") ? "51" + clean : clean;
    return jpaRepository.findFirstByNormalizedDigits(clean, with51).map(mapper::toDomain);
  }

  @Override
  public List<Cliente> findAll() {
    return jpaRepository.findAll().stream()
            .map(mapper::toDomain).toList();
  }

  @Override
  public List<Cliente> findByTier(String tier) {
    return jpaRepository.findByTier(tier).stream()
            .map(mapper::toDomain).toList();
  }

  @Override
  public void deleteById(UUID id) {
    jpaRepository.deleteById(id);
  }

  @Override
  public boolean existsById(UUID id) {
    return jpaRepository.existsById(id);
  }

  @Override
  public Page<Cliente> findAllPaginado(Pageable pageable) {
    return jpaRepository.findAll(pageable).map(mapper::toDomain);
  }

  @Override
  public Page<Cliente> findByTierPaginado(String tier, Pageable pageable) {
    return jpaRepository.findByTier(tier, pageable).map(mapper::toDomain);
  }

  @Override
  public Page<Cliente> findByFiltros(String tier, String search, Pageable pageable) {
    Specification<ClienteEntity> spec = (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (tier != null && !tier.isBlank()) {
        predicates.add(cb.equal(root.get("tier"), tier.trim()));
      }
      if (search != null && !search.isBlank()) {
        String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
        predicates.add(cb.or(
                cb.like(cb.lower(cb.coalesce(root.get("name"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("phone"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("email"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("address"), "")), pattern)
        ));
      }
      return cb.and(predicates.toArray(new Predicate[0]));
    };
    return jpaRepository.findAll(spec, pageable).map(mapper::toDomain);
  }
}