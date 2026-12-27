package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.infrastructure.persistence.entity.NotificacionEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificacionJpaRepository extends JpaRepository<NotificacionEntity, UUID> {

  Optional<NotificacionEntity> findFirstByDedupeKeyOrderByCreatedAtDesc(String dedupeKey);

  @Query("""
          SELECT n FROM NotificacionEntity n
          WHERE (:isAdmin = true OR UPPER(n.targetRole) = 'ALL')
            AND (n.targetUserId IS NULL OR n.targetUserId = :userId)
          ORDER BY n.createdAt DESC
          """)
  List<NotificacionEntity> findVisibleFor(
          @Param("userId") UUID userId,
          @Param("isAdmin") boolean isAdmin,
          Pageable pageable);

  @Modifying
  @Query("""
          UPDATE NotificacionEntity n SET n.read = true
          WHERE n.read = false
            AND (:isAdmin = true OR UPPER(n.targetRole) = 'ALL')
            AND (n.targetUserId IS NULL OR n.targetUserId = :userId)
          """)
  void markAllReadFor(@Param("userId") UUID userId, @Param("isAdmin") boolean isAdmin);

  @Modifying
  @Query("""
          DELETE FROM NotificacionEntity n
          WHERE n.read = true
            AND (:isAdmin = true OR UPPER(n.targetRole) = 'ALL')
            AND (n.targetUserId IS NULL OR n.targetUserId = :userId)
          """)
  void deleteReadFor(@Param("userId") UUID userId, @Param("isAdmin") boolean isAdmin);

  @Modifying
  @Query("""
          DELETE FROM NotificacionEntity n
          WHERE (:isAdmin = true OR UPPER(n.targetRole) = 'ALL')
            AND (n.targetUserId IS NULL OR n.targetUserId = :userId)
          """)
  void deleteAllFor(@Param("userId") UUID userId, @Param("isAdmin") boolean isAdmin);
}
