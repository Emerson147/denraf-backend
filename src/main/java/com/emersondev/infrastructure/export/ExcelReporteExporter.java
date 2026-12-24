package com.emersondev.infrastructure.export;

import com.emersondev.domain.model.ReporteVentas;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Component
class ExcelReporteExporter {

  private static final DateTimeFormatter FORMATTER =
          DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  byte[] export(ReporteVentas reporte, String businessName, String currency) {
    try (Workbook wb = new XSSFWorkbook();
         ByteArrayOutputStream out = new ByteArrayOutputStream()) {

      CellStyle headerStyle = wb.createCellStyle();
      Font headerFont = wb.createFont();
      headerFont.setBold(true);
      headerFont.setFontHeightInPoints((short) 11);
      headerFont.setColor(IndexedColors.WHITE.getIndex());
      headerStyle.setFont(headerFont);
      headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
      headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

      CellStyle numberStyle = wb.createCellStyle();
      DataFormat format = wb.createDataFormat();
      numberStyle.setDataFormat(format.getFormat("#,##0.00"));

      crearHojaResumen(wb, reporte, businessName, currency, headerStyle, numberStyle);
      crearHojaProductos(wb, reporte, currency, headerStyle, numberStyle);
      crearHojaABC(wb, reporte, currency, headerStyle, numberStyle);
      crearHojaVendedores(wb, reporte, currency, headerStyle, numberStyle);

      wb.write(out);
      return out.toByteArray();
    } catch (IOException ex) {
      throw new UncheckedIOException("Error generando reporte Excel", ex);
    }
  }

  private void crearHojaResumen(
          Workbook wb,
          ReporteVentas reporte,
          String businessName,
          String currency,
          CellStyle headerStyle,
          CellStyle numberStyle) {

    Sheet sheet = wb.createSheet("Resumen");
    sheet.setColumnWidth(0, 8000);
    sheet.setColumnWidth(1, 5500);

    int row = 0;
    Row titulo = sheet.createRow(row++);
    Cell tituloCell = titulo.createCell(0);
    String periodo = reporte.getPeriodo() != null ? reporte.getPeriodo().toUpperCase() : "REPORTE";
    tituloCell.setCellValue("REPORTE " + businessName.toUpperCase() + " — " + periodo);
    tituloCell.setCellStyle(headerStyle);

    row++;

    String rango = (reporte.getDesde() != null ? reporte.getDesde().format(FORMATTER) : "-")
            + " -> "
            + (reporte.getHasta() != null ? reporte.getHasta().format(FORMATTER) : "-");

    crearFila(sheet, row++, "Periodo", rango);
    crearFilaNumero(sheet, row++, numberStyle, "Ingresos Totales (" + currency + ")", reporte.getIngresosTotales());
    crearFilaNumero(sheet, row++, numberStyle, "Ganancia Neta (" + currency + ")", reporte.getGananciaNeta());
    crearFila(sheet, row++, "Total Ventas", String.valueOf(nullSafeInt(reporte.getTotalVentas())));
    crearFila(sheet, row++, "Productos Vendidos", String.valueOf(nullSafeInt(reporte.getProductosVendidos())));
    crearFilaNumero(sheet, row++, numberStyle, "Ticket Promedio (" + currency + ")", reporte.getTicketPromedio());
    crearFilaNumero(sheet, row++, numberStyle, "Ventas Ferias (" + currency + ")", reporte.getVentasFerias());
    crearFilaNumero(sheet, row++, numberStyle, "Ventas Tienda (" + currency + ")", reporte.getVentasTienda());
    crearFila(sheet, row++, "Mejor Feria", reporte.getMejorFeria() != null ? reporte.getMejorFeria() : "-");
  }

  private void crearHojaProductos(
          Workbook wb,
          ReporteVentas reporte,
          String currency,
          CellStyle headerStyle,
          CellStyle numberStyle) {

    Sheet sheet = wb.createSheet("Top Productos");
    sheet.setColumnWidth(0, 8000);
    sheet.setColumnWidth(1, 5000);
    sheet.setColumnWidth(2, 4000);
    sheet.setColumnWidth(3, 4000);
    sheet.setColumnWidth(4, 4000);

    escribirHeader(sheet, headerStyle,
            "Producto", "Categoria", "Unidades", "Ingresos (" + currency + ")", "Margen %");

    int row = 1;
    if (reporte.getTopProductos() != null) {
      for (var p : reporte.getTopProductos()) {
        Row r = sheet.createRow(row++);
        r.createCell(0).setCellValue(safeExcelText(p.nombre()));
        r.createCell(1).setCellValue(safeExcelText(p.categoria()));
        r.createCell(2).setCellValue(nullSafeInt(p.unidadesVendidas()));
        setNumero(r.createCell(3), p.ingresos(), numberStyle);
        r.createCell(4).setCellValue(p.margen() != null ? p.margen().doubleValue() : 0.0);
      }
    }
  }

  private void crearHojaABC(
          Workbook wb,
          ReporteVentas reporte,
          String currency,
          CellStyle headerStyle,
          CellStyle numberStyle) {

    Sheet sheet = wb.createSheet("Analisis ABC");
    sheet.setColumnWidth(0, 3000);
    sheet.setColumnWidth(1, 8000);
    sheet.setColumnWidth(2, 5000);
    sheet.setColumnWidth(3, 4000);
    sheet.setColumnWidth(4, 4000);
    sheet.setColumnWidth(5, 4000);

    escribirHeader(sheet, headerStyle,
            "Clase", "Producto", "Categoria", "Unidades", "Ingresos (" + currency + ")", "% del Total");

    List<ReporteVentas.ProductoABC> todos = new ArrayList<>();
    if (reporte.getProductosA() != null) todos.addAll(reporte.getProductosA());
    if (reporte.getProductosB() != null) todos.addAll(reporte.getProductosB());
    if (reporte.getProductosC() != null) todos.addAll(reporte.getProductosC());

    int row = 1;
    for (var p : todos) {
      Row r = sheet.createRow(row++);
      r.createCell(0).setCellValue(safeExcelText(p.clasificacion()));
      r.createCell(1).setCellValue(safeExcelText(p.nombre()));
      r.createCell(2).setCellValue(safeExcelText(p.categoria()));
      r.createCell(3).setCellValue(nullSafeInt(p.unidades()));
      setNumero(r.createCell(4), p.ingresos(), numberStyle);
      r.createCell(5).setCellValue(p.porcentajeDelTotal() != null ? p.porcentajeDelTotal() : 0.0);
    }
  }

  private void crearHojaVendedores(
          Workbook wb,
          ReporteVentas reporte,
          String currency,
          CellStyle headerStyle,
          CellStyle numberStyle) {

    Sheet sheet = wb.createSheet("Vendedores");
    sheet.setColumnWidth(0, 6000);
    sheet.setColumnWidth(1, 4000);
    sheet.setColumnWidth(2, 4000);
    sheet.setColumnWidth(3, 4000);
    sheet.setColumnWidth(4, 4000);

    escribirHeader(sheet, headerStyle,
            "Vendedor", "Ventas", "Ingresos (" + currency + ")", "Ticket Prom. (" + currency + ")", "Participacion %");

    int row = 1;
    if (reporte.getVentasPorVendedor() != null) {
      for (var v : reporte.getVentasPorVendedor()) {
        Row r = sheet.createRow(row++);
        r.createCell(0).setCellValue(safeExcelText(v.nombre()));
        r.createCell(1).setCellValue(nullSafeInt(v.totalVentas()));
        setNumero(r.createCell(2), v.totalIngresos(), numberStyle);
        setNumero(r.createCell(3), v.ticketPromedio(), numberStyle);
        r.createCell(4).setCellValue(v.participacion() != null ? v.participacion() : 0.0);
      }
    }
  }

  private void escribirHeader(Sheet sheet, CellStyle headerStyle, String... cols) {
    Row header = sheet.createRow(0);
    for (int i = 0; i < cols.length; i++) {
      Cell cell = header.createCell(i);
      cell.setCellValue(cols[i]);
      cell.setCellStyle(headerStyle);
    }
  }

  private void crearFila(Sheet sheet, int rowNum, String label, String value) {
    Row row = sheet.createRow(rowNum);
    row.createCell(0).setCellValue(label);
    row.createCell(1).setCellValue(safeExcelText(value));
  }

  private void crearFilaNumero(
          Sheet sheet, int rowNum, CellStyle style, String label, BigDecimal value) {
    Row row = sheet.createRow(rowNum);
    row.createCell(0).setCellValue(label);
    setNumero(row.createCell(1), value, style);
  }

  private void setNumero(Cell cell, BigDecimal value, CellStyle style) {
    cell.setCellValue(value != null ? value.doubleValue() : 0.0);
    cell.setCellStyle(style);
  }

  private int nullSafeInt(Integer value) {
    return value != null ? value : 0;
  }

  static String safeExcelText(String value) {
    if (value == null || value.isEmpty()) {
      return "";
    }
    char first = value.charAt(0);
    if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
      return "'" + value;
    }
    return value;
  }
}
