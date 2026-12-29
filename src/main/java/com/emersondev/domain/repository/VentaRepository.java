package com.emersondev.domain.repository;

import com.emersondev.domain.model.ProductoVentaResumen;
import com.emersondev.domain.model.Venta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VentaRepository {

  Venta save(Venta venta);

  Optional<Venta> findById(UUID id);

  Optional<Venta> findBySaleNumber(String saleNumber);

  List<Venta> findAll();

  List<Venta> findByUserId(UUID userId);

  List<Venta> findByStatus(String status);

  List<Venta> findByFecha(LocalDateTime desde, LocalDateTime hasta);

  List<Venta> findByStatusAndFecha(String status, LocalDateTime desde, LocalDateTime hasta);

  List<Venta> findTopByStatusOrderByCreatedAtDesc(String status, int limit);

  List<Venta> findCompletedByVendedorOrUserId(UUID userId);

  List<ProductoVentaResumen> findResumenVentasPorProducto(LocalDateTime hace30Dias);

  void deleteById(UUID id);

  void desvincularClienteDeVentas(UUID customerId);

  boolean existsById(UUID id);

  boolean existsByProductId(UUID productId);

  Long countAll();

  Long nextSaleSequence();

  Page<Venta> findAllPaginado(Pageable pageable);

  Page<Venta> findByStatusPaginado(String status, Pageable pageable);

  Page<Venta> findByFiltros(
          String status,
          LocalDateTime desde,
          LocalDateTime hasta,
          Pageable pageable);
}
