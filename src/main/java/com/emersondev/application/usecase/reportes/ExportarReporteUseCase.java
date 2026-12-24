package com.emersondev.application.usecase.reportes;

import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.port.ReporteExporter;
import com.emersondev.domain.repository.ConfiguracionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExportarReporteUseCase {

  private static final String BUSINESS_DEFAULT = "DenRaf";
  private static final String CURRENCY_DEFAULT = "S/";

  private final ReporteExporter reporteExporter;
  private final ConfiguracionRepository configuracionRepository;

  public byte[] exportarExcel(ReporteVentas reporte) {
    ExportContext ctx = resolverContexto();
    return reporteExporter.exportarExcel(reporte, ctx.businessName(), ctx.currencySymbol());
  }

  public byte[] exportarPDF(ReporteVentas reporte) {
    ExportContext ctx = resolverContexto();
    return reporteExporter.exportarPdf(reporte, ctx.businessName(), ctx.currencySymbol());
  }

  public byte[] exportarCSV(ReporteVentas reporte) {
    ExportContext ctx = resolverContexto();
    return reporteExporter.exportarCsv(reporte, ctx.businessName(), ctx.currencySymbol());
  }

  private ExportContext resolverContexto() {
    return configuracionRepository.obtenerConfiguracionGlobal()
            .map(this::toContext)
            .orElse(new ExportContext(BUSINESS_DEFAULT, CURRENCY_DEFAULT));
  }

  private ExportContext toContext(Configuracion config) {
    String nombre = config.getBusinessName() != null && !config.getBusinessName().isBlank()
            ? config.getBusinessName().trim()
            : BUSINESS_DEFAULT;
    String simbolo = switch (config.getCurrency() != null ? config.getCurrency().toUpperCase() : "PEN") {
      case "USD" -> "$";
      case "EUR" -> "EUR";
      default -> CURRENCY_DEFAULT;
    };
    return new ExportContext(nombre, simbolo);
  }

  private record ExportContext(String businessName, String currencySymbol) {
  }
}
