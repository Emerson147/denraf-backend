package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.infrastructure.persistence.entity.ClienteEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClienteJpaRepository
        extends JpaRepository<ClienteEntity, UUID>, JpaSpecificationExecutor<ClienteEntity> {

  Optional<ClienteEntity> findByPhone(String phone);
  List<ClienteEntity> findByTier(String tier);

  @Query(value = """
          SELECT * FROM clientes
           WHERE phone IS NOT NULL
             AND regexp_replace(phone, '[^0-9]', '', 'g') IN (:digits, :with51)
           LIMIT 1
          """, nativeQuery = true)
  Optional<ClienteEntity> findFirstByNormalizedDigits(
          @Param("digits") String digits,
          @Param("with51") String with51);

  Page<ClienteEntity> findAll(Pageable pageable);
  Page<ClienteEntity> findByTier(String tier, Pageable pageable);
}
