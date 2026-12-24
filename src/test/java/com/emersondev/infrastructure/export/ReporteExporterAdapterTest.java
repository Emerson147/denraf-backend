package com.emersondev.infrastructure.export;

import com.emersondev.application.usecase.reportes.ExportarReporteUseCase;
import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.repository.ConfiguracionRepository;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Exportadores de reportes — Excel, PDF y CSV seguros contra formula injection")
class ReporteExporterAdapterTest {

  @Mock
  private ConfiguracionRepository configuracionRepository;

  @Test
  @DisplayName("ExportarReporteUseCase delega a infraestructura, usa configuracion y neutraliza formula injection (CWE-1236)")
  void exportarReporte_generaExcelPdfCsvYNeutralizaFormulas() throws Exception {
    ReporteExporterAdapter adapter = new ReporteExporterAdapter(
            new ExcelReporteExporter(),
            new PdfReporteExporter(),
            new CsvReporteExporter());
    ExportarReporteUseCase exportUseCase = new ExportarReporteUseCase(adapter, configuracionRepository);

    Configuracion config = Configuracion.builder()
            .businessName("DenRaf Moda")
            .currency("USD")
            .build();
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.of(config));

    ReporteVentas reporte = new ReporteVentas();
    reporte.setPeriodo("semana");
    reporte.setIngresosTotales(new BigDecimal("1250.50"));
    reporte.setGananciaNeta(new BigDecimal("450.25"));
    reporte.setTotalVentas(5);
    reporte.setProductosVendidos(9);
    reporte.setTicketPromedio(new BigDecimal("250.10"));
    reporte.setTopProductos(List.of(
            new ReporteVentas.ProductoReporte(
                    "=CMD|' /C calc'!A0", "+Polos", 4, new BigDecimal("400.00"), new BigDecimal("35.0"))));
    reporte.setVentasPorVendedor(List.of(
            new ReporteVentas.VendedorReporte("@admin", 5, new BigDecimal("1250.50"), new BigDecimal("250.10"), 100.0)));

    byte[] csvBytes = exportUseCase.exportarCSV(reporte);
    assertThat(csvBytes[0]).isEqualTo((byte) 0xEF);
    assertThat(csvBytes[1]).isEqualTo((byte) 0xBB);
    assertThat(csvBytes[2]).isEqualTo((byte) 0xBF);
    String csvText = new String(csvBytes, 3, csvBytes.length - 3, StandardCharsets.UTF_8);
    assertThat(csvText).contains("DenRaf Moda");
    assertThat(csvText).contains("Ingresos Totales ($)");
    assertThat(csvText).contains("'=CMD|' /C calc'!A0");
    assertThat(csvText).contains("'+Polos");
    assertThat(csvText).contains("'@admin");

    byte[] excelBytes = exportUseCase.exportarExcel(reporte);
    assertThat(excelBytes.length).isGreaterThan(100);
    try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
      assertThat(wb.getNumberOfSheets()).isEqualTo(4);
      String celdaProducto = wb.getSheet("Top Productos").getRow(1).getCell(0).getStringCellValue();
      assertThat(celdaProducto).isEqualTo("'=CMD|' /C calc'!A0");
      String tituloResumen = wb.getSheet("Resumen").getRow(0).getCell(0).getStringCellValue();
      assertThat(tituloResumen).contains("DENRAF MODA");
    }

    byte[] pdfBytes = exportUseCase.exportarPDF(reporte);
    assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
  }
}
