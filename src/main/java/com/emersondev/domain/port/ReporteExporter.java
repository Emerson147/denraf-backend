package com.emersondev.domain.port;

import com.emersondev.domain.model.ReporteVentas;

public interface ReporteExporter {

  byte[] exportarExcel(ReporteVentas reporte, String businessName, String currencySymbol);

  byte[] exportarPdf(ReporteVentas reporte, String businessName, String currencySymbol);

  byte[] exportarCsv(ReporteVentas reporte, String businessName, String currencySymbol);
}
