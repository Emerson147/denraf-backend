package com.emersondev.infrastructure.export;

import com.emersondev.domain.model.ReporteVentas;
import com.opencsv.CSVWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
class CsvReporteExporter {

  private static final DateTimeFormatter FORMATTER =
          DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  byte[] export(ReporteVentas reporte, String businessName, String currency) {
    try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      // Escribir BOM UTF-8 ANTES de envolver en OutputStreamWriter / CSVWriter
      out.write(0xEF);
      out.write(0xBB);
      out.write(0xBF);

      try (CSVWriter csv = new CSVWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
        csv.writeNext(new String[]{"=== RESUMEN " + safe(businessName) + " ==="});
        csv.writeNext(new String[]{"Periodo", safe(reporte.getPeriodo())});
        csv.writeNext(new String[]{"Desde", reporte.getDesde() != null ? reporte.getDesde().format(FORMATTER) : "-"});
        csv.writeNext(new String[]{"Hasta", reporte.getHasta() != null ? reporte.getHasta().format(FORMATTER) : "-"});
        csv.writeNext(new String[]{"Ingresos Totales (" + currency + ")", String.valueOf(reporte.getIngresosTotales())});
        csv.writeNext(new String[]{"Ganancia Neta (" + currency + ")", String.valueOf(reporte.getGananciaNeta())});
        csv.writeNext(new String[]{"Total Ventas", String.valueOf(reporte.getTotalVentas())});
        csv.writeNext(new String[]{"Ticket Promedio (" + currency + ")", String.valueOf(reporte.getTicketPromedio())});
        csv.writeNext(new String[]{""});

        csv.writeNext(new String[]{"=== TOP PRODUCTOS ==="});
        csv.writeNext(new String[]{"Producto", "Categoria", "Unidades", "Ingresos", "Margen %"});
        if (reporte.getTopProductos() != null) {
          reporte.getTopProductos().forEach(p -> csv.writeNext(new String[]{
                  safe(p.nombre()),
                  safe(p.categoria()),
                  String.valueOf(p.unidadesVendidas()),
                  String.valueOf(p.ingresos()),
                  String.valueOf(p.margen())
          }));
        }
        csv.writeNext(new String[]{""});

        csv.writeNext(new String[]{"=== ANALISIS ABC ==="});
        csv.writeNext(new String[]{"Clase", "Producto", "Categoria", "Unidades", "Ingresos", "% del Total"});
        escribirProductosABC(csv, reporte.getProductosA());
        escribirProductosABC(csv, reporte.getProductosB());
        escribirProductosABC(csv, reporte.getProductosC());
        csv.writeNext(new String[]{""});

        csv.writeNext(new String[]{"=== VENDEDORES ==="});
        csv.writeNext(new String[]{"Vendedor", "Ventas", "Ingresos", "Ticket Prom.", "Participacion %"});
        if (reporte.getVentasPorVendedor() != null) {
          reporte.getVentasPorVendedor().forEach(v -> csv.writeNext(new String[]{
                  safe(v.nombre()),
                  String.valueOf(v.totalVentas()),
                  String.valueOf(v.totalIngresos()),
                  String.valueOf(v.ticketPromedio()),
                  String.valueOf(v.participacion())
          }));
        }
      }

      return out.toByteArray();
    } catch (IOException ex) {
      throw new UncheckedIOException("Error generando reporte CSV", ex);
    }
  }

  private void escribirProductosABC(CSVWriter csv, List<ReporteVentas.ProductoABC> productos) {
    if (productos == null) {
      return;
    }
    productos.forEach(p -> csv.writeNext(new String[]{
            safe(p.clasificacion()),
            safe(p.nombre()),
            safe(p.categoria()),
            String.valueOf(p.unidades()),
            String.valueOf(p.ingresos()),
            String.valueOf(p.porcentajeDelTotal())
    }));
  }

  // Mitiga CSV Formula Injection (CWE-1236)
  static String safe(String value) {
    return ExcelReporteExporter.safeExcelText(value);
  }
}
