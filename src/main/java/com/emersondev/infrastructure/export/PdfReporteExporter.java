package com.emersondev.infrastructure.export;

import com.emersondev.domain.model.ReporteVentas;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

@Component
class PdfReporteExporter {

  private static final DateTimeFormatter FORMATTER =
          DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  byte[] export(ReporteVentas reporte, String businessName, String currency) {
    try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Document doc = new Document(PageSize.A4);
      PdfWriter.getInstance(doc, out);
      doc.open();
      try {
        escribirContenido(doc, reporte, businessName, currency);
      } finally {
        if (doc.isOpen()) {
          doc.close();
        }
      }
      return out.toByteArray();
    } catch (DocumentException ex) {
      throw new IllegalStateException("Error generando reporte PDF", ex);
    } catch (IOException ex) {
      throw new UncheckedIOException("Error de E/S generando reporte PDF", ex);
    }
  }

  private void escribirContenido(
          Document doc,
          ReporteVentas reporte,
          String businessName,
          String currency) throws DocumentException {

    Color navy = new Color(0, 51, 102);
    Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, navy);
    Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, navy);
    Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
    Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);

    Paragraph titulo = new Paragraph("REPORTE " + businessName.toUpperCase(), titleFont);
    titulo.setAlignment(Element.ALIGN_CENTER);
    doc.add(titulo);

    String periodo = reporte.getPeriodo() != null ? reporte.getPeriodo().toUpperCase() : "REPORTE";
    String desde = reporte.getDesde() != null ? reporte.getDesde().format(FORMATTER) : "-";
    String hasta = reporte.getHasta() != null ? reporte.getHasta().format(FORMATTER) : "-";

    Paragraph subtitulo = new Paragraph(periodo + " | " + desde + " -> " + hasta, normalFont);
    subtitulo.setAlignment(Element.ALIGN_CENTER);
    subtitulo.setSpacingAfter(20);
    doc.add(subtitulo);

    doc.add(new Paragraph("RESUMEN EJECUTIVO", sectionFont));
    doc.add(new LineSeparator());

    PdfPTable resumenTable = new PdfPTable(2);
    resumenTable.setWidthPercentage(100);
    resumenTable.setSpacingBefore(10);
    resumenTable.setSpacingAfter(20);

    agregarFila(resumenTable, "Ingresos Totales", formatMoney(currency, reporte.getIngresosTotales()), boldFont, normalFont);
    agregarFila(resumenTable, "Ganancia Neta", formatMoney(currency, reporte.getGananciaNeta()), boldFont, normalFont);
    agregarFila(resumenTable, "Total Ventas", String.valueOf(nullSafeInt(reporte.getTotalVentas())), boldFont, normalFont);
    agregarFila(resumenTable, "Productos Vendidos", String.valueOf(nullSafeInt(reporte.getProductosVendidos())), boldFont, normalFont);
    agregarFila(resumenTable, "Ticket Promedio", formatMoney(currency, reporte.getTicketPromedio()), boldFont, normalFont);
    agregarFila(resumenTable, "Ventas Ferias", formatMoney(currency, reporte.getVentasFerias()), boldFont, normalFont);
    agregarFila(resumenTable, "Ventas Tienda", formatMoney(currency, reporte.getVentasTienda()), boldFont, normalFont);
    doc.add(resumenTable);

    doc.add(new Paragraph("TOP PRODUCTOS", sectionFont));
    doc.add(new LineSeparator());

    if (reporte.getTopProductos() != null && !reporte.getTopProductos().isEmpty()) {
      PdfPTable prodTable = new PdfPTable(4);
      prodTable.setWidthPercentage(100);
      prodTable.setSpacingBefore(10);
      prodTable.setSpacingAfter(20);
      prodTable.setWidths(new float[]{3f, 1.5f, 1.5f, 1.5f});

      agregarHeader(prodTable, "Producto", navy);
      agregarHeader(prodTable, "Unidades", navy);
      agregarHeader(prodTable, "Ingresos", navy);
      agregarHeader(prodTable, "Margen %", navy);

      reporte.getTopProductos().stream().limit(10).forEach(p -> {
        prodTable.addCell(new Phrase(p.nombre() != null ? p.nombre() : "-", normalFont));
        prodTable.addCell(new Phrase(String.valueOf(nullSafeInt(p.unidadesVendidas())), normalFont));
        prodTable.addCell(new Phrase(formatMoney(currency, p.ingresos()), normalFont));
        prodTable.addCell(new Phrase((p.margen() != null ? p.margen() : BigDecimal.ZERO) + "%", normalFont));
      });

      doc.add(prodTable);
    }

    doc.add(new Paragraph("ANALISIS ABC", sectionFont));
    doc.add(new LineSeparator());

    PdfPTable abcTable = new PdfPTable(3);
    abcTable.setWidthPercentage(100);
    abcTable.setSpacingBefore(10);

    int countA = reporte.getProductosA() != null ? reporte.getProductosA().size() : 0;
    int countB = reporte.getProductosB() != null ? reporte.getProductosB().size() : 0;
    int countC = reporte.getProductosC() != null ? reporte.getProductosC().size() : 0;

    agregarCeldaColor(abcTable, "A — Productos Estrella\n" + countA + " productos (80% ingresos)", new Color(39, 174, 96));
    agregarCeldaColor(abcTable, "B — Productos Regulares\n" + countB + " productos (15% ingresos)", new Color(243, 156, 18));
    agregarCeldaColor(abcTable, "C — Productos Lentos\n" + countC + " productos (5% ingresos)", new Color(231, 76, 60));

    doc.add(abcTable);
  }

  private void agregarFila(
          PdfPTable table, String label, String value, Font boldFont, Font normalFont) {
    table.addCell(new Phrase(label, boldFont));
    table.addCell(new Phrase(value, normalFont));
  }

  private void agregarHeader(PdfPTable table, String text, Color color) {
    PdfPCell cell = new PdfPCell(new Phrase(
            text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE)));
    cell.setBackgroundColor(color);
    cell.setPadding(5);
    table.addCell(cell);
  }

  private void agregarCeldaColor(PdfPTable table, String text, Color color) {
    PdfPCell cell = new PdfPCell(new Phrase(
            text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE)));
    cell.setBackgroundColor(color);
    cell.setPadding(10);
    cell.setHorizontalAlignment(Element.ALIGN_CENTER);
    table.addCell(cell);
  }

  private String formatMoney(String currency, BigDecimal amount) {
    return currency + " " + (amount != null ? amount : BigDecimal.ZERO);
  }

  private int nullSafeInt(Integer value) {
    return value != null ? value : 0;
  }
}
