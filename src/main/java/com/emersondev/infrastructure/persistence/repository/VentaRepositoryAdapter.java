package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.ProductoVentaResumen;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.repository.VentaRepository;
import com.emersondev.infrastructure.persistence.entity.VentaEntity;
import com.emersondev.infrastructure.persistence.mapper.VentaMapper;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VentaRepositoryAdapter implements VentaRepository {

  private final VentaJpaRepository jpaRepository;
  private final VentaMapper mapper;

  @Override
  @Transactional
  public Venta save(Venta venta) {
    return mapper.toDomain(jpaRepository.save(mapper.toEntity(venta)));
  }

  @Override
  public Optional<Venta> findById(UUID id) {
    return jpaRepository.findById(id).map(mapper::toDomain);
  }

  @Override
  public Optional<Venta> findBySaleNumber(String saleNumber) {
    return jpaRepository.findBySaleNumber(saleNumber).map(mapper::toDomain);
  }

  @Override
  public List<Venta> findAll() {
    return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<Venta> findByUserId(UUID userId) {
    return jpaRepository.findByUserId(userId).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<Venta> findByStatus(String status) {
    return jpaRepository.findByStatus(status).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<Venta> findByFecha(LocalDateTime desde, LocalDateTime hasta) {
    return jpaRepository.findByFecha(desde, hasta).stream().map(mapper::toDomain).toList();
  }

  @Override
  public List<Venta> findByStatusAndFecha(String status, LocalDateTime desde, LocalDateTime hasta) {
    return jpaRepository.findByStatusAndFecha(status, desde, hasta).stream()
            .map(mapper::toDomain)
            .toList();
  }

  @Override
  public List<Venta> findTopByStatusOrderByCreatedAtDesc(String status, int limit) {
    if (limit <= 0) {
      return List.of();
    }
    return jpaRepository.findByStatusOrderByCreatedAtDesc(status, PageRequest.of(0, limit))
            .stream()
            .map(mapper::toDomain)
            .toList();
  }

  @Override
  public List<Venta> findCompletedByVendedorOrUserId(UUID userId) {
    return jpaRepository.findCompletedByVendedorOrUserId(userId).stream()
            .map(mapper::toDomain)
            .toList();
  }

  @Override
  public List<ProductoVentaResumen> findResumenVentasPorProducto(LocalDateTime hace30Dias) {
    return jpaRepository.findResumenVentasPorProducto(hace30Dias);
  }

  @Override
  @Transactional
  public void deleteById(UUID id) {
    jpaRepository.deleteById(id);
  }

  @Override
  @Transactional
  public void desvincularClienteDeVentas(UUID customerId) {
    if (customerId != null) {
      jpaRepository.unlinkCustomerFromSales(customerId);
    }
  }

  @Override
  public boolean existsById(UUID id) {
    return jpaRepository.existsById(id);
  }

  @Override
  public boolean existsByProductId(UUID productId) {
    return jpaRepository.existsItemByProductId(productId);
  }

  @Override
  public Long countAll() {
    return jpaRepository.count();
  }

  @Override
  public Long nextSaleSequence() {
    return jpaRepository.nextSaleSequence();
  }

  @Override
  public Page<Venta> findAllPaginado(Pageable pageable) {
    return jpaRepository.findAll(pageable).map(mapper::toDomain);
  }

  @Override
  public Page<Venta> findByStatusPaginado(String status, Pageable pageable) {
    return jpaRepository.findByStatus(status, pageable).map(mapper::toDomain);
  }

  @Override
  public Page<Venta> findByFiltros(
          String status,
          LocalDateTime desde,
          LocalDateTime hasta,
          Pageable pageable) {

    Specification<VentaEntity> spec = (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (status != null && !status.isBlank()) {
        predicates.add(cb.equal(root.get("status"), status.trim()));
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
