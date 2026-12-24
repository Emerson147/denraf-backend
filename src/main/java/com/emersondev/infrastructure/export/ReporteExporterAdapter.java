package com.emersondev.infrastructure.export;

import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.port.ReporteExporter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReporteExporterAdapter implements ReporteExporter {

  private final ExcelReporteExporter excelExporter;
  private final PdfReporteExporter pdfExporter;
  private final CsvReporteExporter csvExporter;

  @Override
  public byte[] exportarExcel(ReporteVentas reporte, String businessName, String currencySymbol) {
    return excelExporter.export(reporte, businessName, currencySymbol);
  }

  @Override
  public byte[] exportarPdf(ReporteVentas reporte, String businessName, String currencySymbol) {
    return pdfExporter.export(reporte, businessName, currencySymbol);
  }

  @Override
  public byte[] exportarCsv(ReporteVentas reporte, String businessName, String currencySymbol) {
    return csvExporter.export(reporte, businessName, currencySymbol);
  }
}
