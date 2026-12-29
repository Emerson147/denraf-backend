package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.ProductoVentaResumen;
import com.emersondev.infrastructure.persistence.entity.VentaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VentaJpaRepository
        extends JpaRepository<VentaEntity, UUID>, JpaSpecificationExecutor<VentaEntity> {

  @Override
  @EntityGraph(attributePaths = "items")
  Optional<VentaEntity> findById(UUID id);

  @EntityGraph(attributePaths = "items")
  Optional<VentaEntity> findBySaleNumber(String saleNumber);

  @EntityGraph(attributePaths = "items")
  List<VentaEntity> findByUserId(UUID userId);

  @EntityGraph(attributePaths = "items")
  List<VentaEntity> findByStatus(String status);

  @EntityGraph(attributePaths = "items")
  @Query("SELECT v FROM VentaEntity v WHERE v.createdAt BETWEEN :desde AND :hasta ORDER BY v.createdAt DESC")
  List<VentaEntity> findByFecha(
          @Param("desde") LocalDateTime desde,
          @Param("hasta") LocalDateTime hasta);

  @EntityGraph(attributePaths = "items")
  @Query("SELECT v FROM VentaEntity v WHERE v.status = :status AND v.createdAt BETWEEN :desde AND :hasta ORDER BY v.createdAt DESC")
  List<VentaEntity> findByStatusAndFecha(
          @Param("status") String status,
          @Param("desde") LocalDateTime desde,
          @Param("hasta") LocalDateTime hasta);

  @EntityGraph(attributePaths = "items")
  @Query("SELECT v FROM VentaEntity v WHERE v.status = 'completed' AND (v.vendedorId = :userId OR v.userId = :userId)")
  List<VentaEntity> findCompletedByVendedorOrUserId(@Param("userId") UUID userId);

  // Sin @EntityGraph en consultas paginadas/limitadas para evitar HHH90003004; @BatchSize carga items en lote
  List<VentaEntity> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

  Page<VentaEntity> findByStatus(String status, Pageable pageable);

  @Query("""
          SELECT new com.emersondev.domain.model.ProductoVentaResumen(
            i.productId,
            MAX(v.createdAt),
            COALESCE(SUM(CASE WHEN v.createdAt >= :hace30Dias THEN i.quantity ELSE 0 END), 0L)
          )
          FROM VentaItemEntity i
          JOIN i.venta v
          WHERE v.status = 'completed'
            AND i.productId IS NOT NULL
          GROUP BY i.productId
          """)
  List<ProductoVentaResumen> findResumenVentasPorProducto(@Param("hace30Dias") LocalDateTime hace30Dias);

  @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM VentaItemEntity i WHERE i.productId = :productId")
  boolean existsItemByProductId(@Param("productId") UUID productId);

  @Modifying
  @Query("UPDATE VentaEntity v SET v.customerId = null WHERE v.customerId = :customerId")
  void unlinkCustomerFromSales(@Param("customerId") UUID customerId);

  @Query(value = "SELECT nextval('venta_number_seq')", nativeQuery = true)
  Long nextSaleSequence();
}
