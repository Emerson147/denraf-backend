package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.repository.MovimientoRepository;
import com.emersondev.infrastructure.persistence.entity.MovimientoEntity;
import com.emersondev.infrastructure.persistence.mapper.MovimientoMapper;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class MovimientoRepositoryAdapter implements MovimientoRepository {

  private final MovimientoJpaRepository jpaRepository;
  private final MovimientoMapper mapper;

  @Override
  public MovimientoInventario save(MovimientoInventario m) {
    return mapper.toDomain(jpaRepository.save(mapper.toEntity(m)));
  }

  @Override
  public Optional<MovimientoInventario> findById(UUID id) {
    return jpaRepository.findById(id).map(mapper::toDomain);
  }

  @Override
  public List<MovimientoInventario> findAll() {
    return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<MovimientoInventario> findByProductId(UUID productId) {
    return jpaRepository.findByProductId(productId).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<MovimientoInventario> findByType(String type) {
    return jpaRepository.findByType(type).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<MovimientoInventario> findByFecha(LocalDateTime desde, LocalDateTime hasta) {
    return jpaRepository.findByFecha(desde, hasta).stream().map(mapper::toDomain).toList();
  }

  @Override
  public long countByType(String type) {
    return jpaRepository.countByType(type);
  }

  @Override
  public Long nextMovementSequence(String type) {
    return "entrada".equals(type)
            ? jpaRepository.nextEntradaSequence()
            : jpaRepository.nextAjusteSequence();
  }

  @Override
  public Page<MovimientoInventario> findAllPaginado(Pageable pageable) {
    return jpaRepository.findAll(pageable).map(mapper::toDomain);
  }

  @Override
  public Page<MovimientoInventario> findByTypePaginado(String type, Pageable pageable) {
    return jpaRepository.findByType(type, pageable).map(mapper::toDomain);
  }

  @Override
  public Page<MovimientoInventario> findByFiltros(
          String type,
          UUID productId,
          String search,
          LocalDateTime desde,
          LocalDateTime hasta,
          Pageable pageable) {

    Specification<MovimientoEntity> spec = (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (type != null && !type.isBlank()) {
        predicates.add(cb.equal(root.get("type"), type.trim()));
      }
      if (productId != null) {
        predicates.add(cb.equal(root.get("productId"), productId));
      }
      if (search != null && !search.isBlank()) {
        String pattern = "%" + search.trim().toLowerCase(java.util.Locale.ROOT) + "%";
        predicates.add(cb.or(
                cb.like(cb.lower(cb.coalesce(root.get("productName"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("movementNumber"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("supplier"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("invoice"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("reason"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("createdBy"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("size"), "")), pattern),
                cb.like(cb.lower(cb.coalesce(root.get("color"), "")), pattern)
        ));
      }
      if (desde != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), desde));
      }
      if (hasta != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), hasta));
      }
      return cb.and(predicates.toArray(new Predicate[0]));
    };

    return jpaRepository.findAll(spec, pageable).map(mapper::toDomain);
  }
}
