package com.school.learning.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReportCardPdfGenerator {
  private static final DateTimeFormatter DATE_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("UTC"));

  public byte[] generate(
      String schoolName,
      String studentId,
      String academicYearId,
      BigDecimal overallAverage,
      List<SubjectAverage> subjectAverages,
      Instant generatedAt
  ) {
    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4, 36, 36, 48, 36);

    try {
      PdfWriter.getInstance(document, outputStream);
      document.open();

      Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
      Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
      Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 11);

      Paragraph title = new Paragraph("Report Card", titleFont);
      title.setAlignment(Element.ALIGN_CENTER);
      title.setSpacingAfter(12f);
      document.add(title);

      document.add(new Paragraph("School: " + safeText(schoolName), bodyFont));
      document.add(new Paragraph("Academic year: " + safeText(academicYearId), bodyFont));
      document.add(new Paragraph("Student: " + safeText(studentId), bodyFont));
      document.add(new Paragraph("Generated at: " + DATE_FORMATTER.format(generatedAt), bodyFont));
      document.add(new Paragraph(" ", bodyFont));

      Paragraph section = new Paragraph("Subject averages", sectionFont);
      section.setSpacingAfter(8f);
      document.add(section);

      PdfPTable table = new PdfPTable(new float[] {3f, 1.5f, 1.5f, 2f});
      table.setWidthPercentage(100f);
      addHeaderCell(table, "Subject");
      addHeaderCell(table, "Average");
      addHeaderCell(table, "Coefficient");
      addHeaderCell(table, "Appreciation");

      for (SubjectAverage subjectAverage : subjectAverages) {
        addBodyCell(table, safeText(subjectAverage.subjectId()));
        addBodyCell(table, decimal(subjectAverage.average()));
        addBodyCell(table, decimal(subjectAverage.coefficient()));
        addBodyCell(table, appreciation(subjectAverage.average()));
      }

      document.add(table);
      document.add(new Paragraph(" ", bodyFont));
      document.add(new Paragraph("Overall average: " + decimal(overallAverage), sectionFont));

      document.close();
      return outputStream.toByteArray();
    } catch (Exception ex) {
      throw new IllegalStateException("Unable to generate report card PDF", ex);
    } finally {
      if (document.isOpen()) {
        document.close();
      }
    }
  }

  private void addHeaderCell(PdfPTable table, String text) {
    PdfPCell cell = new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11)));
    cell.setHorizontalAlignment(Element.ALIGN_CENTER);
    cell.setPadding(6f);
    table.addCell(cell);
  }

  private void addBodyCell(PdfPTable table, String text) {
    PdfPCell cell = new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA, 10)));
    cell.setPadding(6f);
    table.addCell(cell);
  }

  private String appreciation(BigDecimal value) {
    if (value == null) {
      return "N/A";
    }
    if (value.compareTo(new BigDecimal("16.00")) >= 0) {
      return "Excellent";
    }
    if (value.compareTo(new BigDecimal("14.00")) >= 0) {
      return "Very good";
    }
    if (value.compareTo(new BigDecimal("12.00")) >= 0) {
      return "Good";
    }
    if (value.compareTo(new BigDecimal("10.00")) >= 0) {
      return "Fair";
    }
    return "Needs support";
  }

  private String decimal(BigDecimal value) {
    return value == null ? "N/A" : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
  }

  private String safeText(String value) {
    return value == null || value.isBlank() ? "-" : value;
  }
}
