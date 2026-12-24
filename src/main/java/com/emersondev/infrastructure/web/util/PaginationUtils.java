package com.emersondev.infrastructure.web.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;
import java.util.Set;

public final class PaginationUtils {

  public static final int DEFAULT_SIZE = 10;
  public static final int MAX_SIZE = 100;

  private PaginationUtils() {
  }

  public static Pageable buildPageable(
          int page,
          int size,
          String sortBy,
          String sortDir,
          Set<String> allowedSortFields,
          String defaultSortField) {
    return buildPageable(page, size, sortBy, sortDir, allowedSortFields, Map.of(), defaultSortField);
  }

  public static Pageable buildPageable(
          int page,
          int size,
          String sortBy,
          String sortDir,
          Set<String> allowedSortFields,
          Map<String, String> fieldAliases,
          String defaultSortField) {

    int safePage = Math.max(0, page);
    int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);

    String candidate = sortBy != null ? sortBy.trim() : "";
    if (fieldAliases.containsKey(candidate)) {
      candidate = fieldAliases.get(candidate);
    }

    String safeSort = allowedSortFields.contains(candidate)
            ? candidate
            : defaultSortField;

    Sort sort = "asc".equalsIgnoreCase(sortDir)
            ? Sort.by(safeSort).ascending()
            : Sort.by(safeSort).descending();

    return PageRequest.of(safePage, safeSize, sort);
  }
}
