package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.Achievement;
import com.emersondev.domain.model.UserAchievement;
import com.emersondev.domain.repository.AchievementRepository;
import com.emersondev.infrastructure.persistence.entity.AchievementEntity;
import com.emersondev.infrastructure.persistence.entity.UserAchievementEntity;
import com.emersondev.infrastructure.persistence.mapper.AchievementMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AchievementRepositoryAdapter implements AchievementRepository {

  private final AchievementJpaRepository achievementJpa;
  private final UserAchievementJpaRepository userAchievementJpa;
  private final AchievementMapper mapper;

  @Override
  @Transactional
  public Achievement save(Achievement achievement) {
    return mapper.toDomain(
            achievementJpa.save(mapper.toEntity(achievement)));
  }

  @Override
  public List<Achievement> findAll() {
    return achievementJpa.findAll().stream()
            .map(mapper::toDomain).toList();
  }

  @Override
  public Optional<Achievement> findByKey(String key) {
    return achievementJpa.findByAchievementKey(key)
            .map(mapper::toDomain);
  }

  @Override
  public boolean existsByKey(String key) {
    return achievementJpa.existsByAchievementKey(key);
  }

  @Override
  @Transactional
  public UserAchievement saveUserAchievement(UserAchievement ua) {
    UserAchievementEntity entity = null;
    if (ua.getId() != null) {
      entity = userAchievementJpa.findById(ua.getId()).orElse(null);
    }

    if (entity == null) {
      entity = userAchievementJpa
              .findByUserIdAndAchievement_AchievementKey(
                      ua.getUserId(), ua.getAchievementKey())
              .orElseGet(UserAchievementEntity::new);
    }

    if (entity.getAchievement() == null) {
      AchievementEntity achEntity = achievementJpa
              .findByAchievementKey(ua.getAchievementKey())
              .orElseThrow(() -> new IllegalStateException(
                      "Achievement no encontrado: " + ua.getAchievementKey()));
      entity.setAchievement(achEntity);
    }

    entity.setUserId(ua.getUserId());
    entity.setProgress(ua.getProgress());
    entity.setUnlocked(ua.isUnlocked());
    entity.setUnlockedAt(ua.getUnlockedAt());

    return mapper.toUserDomain(userAchievementJpa.save(entity));
  }

  @Override
  public List<UserAchievement> findByUserId(UUID userId) {
    return userAchievementJpa.findByUserId(userId).stream()
            .map(mapper::toUserDomain)
            .toList();
  }

  @Override
  public Optional<UserAchievement> findByUserIdAndKey(UUID userId, String key) {
    return userAchievementJpa
            .findByUserIdAndAchievement_AchievementKey(userId, key)
            .map(mapper::toUserDomain);
  }

  @Override
  public Map<UUID, Long> countUnlockedByUser() {
    Map<UUID, Long> resultado = new HashMap<>();
    for (Object[] row : userAchievementJpa.countUnlockedGroupedByUser()) {
      UUID userId = (UUID) row[0];
      long count = ((Number) row[1]).longValue();
      if (userId != null) {
        resultado.put(userId, count);
      }
    }
    return resultado;
  }
}
