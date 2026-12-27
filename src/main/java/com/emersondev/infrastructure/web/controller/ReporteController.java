package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.reportes.ExportarReporteUseCase;
import com.emersondev.application.usecase.reportes.ObtenerReporteUseCase;
import com.emersondev.domain.model.ReporteVentas;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final Set<String> PERIODOS_VALIDOS = Set.of("hoy", "semana", "mes", "anio", "custom");

  private final ObtenerReporteUseCase obtenerReporteUseCase;
  private final ExportarReporteUseCase exportarReporteUseCase;

  // GET /api/reportes?periodo=semana|mes|anio
  @GetMapping
  public ResponseEntity<ReporteVentas> obtenerReporte(
          @RequestParam(defaultValue = "semana") String periodo,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime desde,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime hasta) {

    String periodoSeguro = normalizarPeriodo(periodo);
    LocalDateTime[] rango = calcularRango(periodoSeguro, desde, hasta);

    ReporteVentas reporte = obtenerReporteUseCase
            .ejecutar(rango[0], rango[1], periodoSeguro);

    return ResponseEntity.ok(reporte);
  }

  // GET /api/reportes/exportar/excel
  @GetMapping("/exportar/excel")
  public ResponseEntity<byte[]> exportarExcel(
          @RequestParam(defaultValue = "semana") String periodo,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime desde,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime hasta) {

    String periodoSeguro = normalizarPeriodo(periodo);
    LocalDateTime[] rango = calcularRango(periodoSeguro, desde, hasta);
    ReporteVentas reporte = obtenerReporteUseCase
            .ejecutar(rango[0], rango[1], periodoSeguro);

    byte[] excel = exportarReporteUseCase.exportarExcel(reporte);

    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                    attachmentHeader("reporte-denraf-" + periodoSeguro + ".xlsx"))
            .contentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-" +
                            "officedocument.spreadsheetml.sheet"))
            .body(excel);
  }

  // GET /api/reportes/exportar/pdf
  @GetMapping("/exportar/pdf")
  public ResponseEntity<byte[]> exportarPDF(
          @RequestParam(defaultValue = "semana") String periodo,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime desde,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime hasta) {

    String periodoSeguro = normalizarPeriodo(periodo);
    LocalDateTime[] rango = calcularRango(periodoSeguro, desde, hasta);
    ReporteVentas reporte = obtenerReporteUseCase
            .ejecutar(rango[0], rango[1], periodoSeguro);

    byte[] pdf = exportarReporteUseCase.exportarPDF(reporte);

    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                    attachmentHeader("reporte-denraf-" + periodoSeguro + ".pdf"))
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf);
  }

  // GET /api/reportes/exportar/csv
  @GetMapping("/exportar/csv")
  public ResponseEntity<byte[]> exportarCSV(
          @RequestParam(defaultValue = "semana") String periodo,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime desde,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime hasta) {

    String periodoSeguro = normalizarPeriodo(periodo);
    LocalDateTime[] rango = calcularRango(periodoSeguro, desde, hasta);
    ReporteVentas reporte = obtenerReporteUseCase
            .ejecutar(rango[0], rango[1], periodoSeguro);

    byte[] csv = exportarReporteUseCase.exportarCSV(reporte);

    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                    attachmentHeader("reporte-denraf-" + periodoSeguro + ".csv"))
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .body(csv);
  }

  private String normalizarPeriodo(String periodo) {
    if (periodo == null) {
      return "semana";
    }
    String limpio = periodo.trim().toLowerCase(Locale.ROOT);
    return PERIODOS_VALIDOS.contains(limpio) ? limpio : "semana";
  }

  private String attachmentHeader(String filename) {
    return ContentDisposition.attachment()
            .filename(filename, StandardCharsets.UTF_8)
            .build()
            .toString();
  }

  private LocalDateTime[] calcularRango(
          String periodo,
          LocalDateTime desde,
          LocalDateTime hasta) {

    if (desde != null && hasta != null) {
      return new LocalDateTime[]{desde, hasta};
    }

    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);

    return switch (periodo) {
      case "hoy" -> new LocalDateTime[]{
              ahora.toLocalDate().atStartOfDay(),
              ahora};
      case "mes" -> new LocalDateTime[]{
              ahora.withDayOfMonth(1).toLocalDate().atStartOfDay(),
              ahora};
      case "anio" -> new LocalDateTime[]{
              ahora.withDayOfYear(1).toLocalDate().atStartOfDay(),
              ahora};
      default -> new LocalDateTime[]{
              ahora.minusWeeks(1),
              ahora};
    };
  }
}
