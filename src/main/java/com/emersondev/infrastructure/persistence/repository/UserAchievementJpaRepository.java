package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.infrastructure.persistence.entity.UserAchievementEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserAchievementJpaRepository
        extends JpaRepository<UserAchievementEntity, UUID> {

  @EntityGraph(attributePaths = "achievement")
  List<UserAchievementEntity> findByUserId(UUID userId);

  @EntityGraph(attributePaths = "achievement")
  Optional<UserAchievementEntity> findByUserIdAndAchievement_AchievementKey(
          UUID userId, String key);

  @Query("""
          SELECT ua.userId, COUNT(ua)
          FROM UserAchievementEntity ua
          WHERE ua.unlocked = true
          GROUP BY ua.userId
          """)
  List<Object[]> countUnlockedGroupedByUser();
}
