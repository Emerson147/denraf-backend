package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.infrastructure.persistence.entity.VarianteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface VarianteJpaRepository extends JpaRepository<VarianteEntity, UUID> {

  List<VarianteEntity> findByProductId(UUID productId);

  List<VarianteEntity> findByProductIdIn(Collection<UUID> productIds);

  @Modifying
  @Query("DELETE FROM VarianteEntity v WHERE v.productId = :productId")
  void deleteByProductId(@Param("productId") UUID productId);
}
