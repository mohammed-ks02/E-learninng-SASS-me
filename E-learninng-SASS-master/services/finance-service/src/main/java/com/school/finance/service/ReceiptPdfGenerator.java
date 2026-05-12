package com.school.finance.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

@Component
public class ReceiptPdfGenerator {
  private static final DateTimeFormatter DATE_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("UTC"));

  public byte[] generate(
      String schoolName,
      String paymentId,
      String studentId,
      String feePlanName,
      BigDecimal invoiceAmount,
      BigDecimal paymentAmount,
      String currency,
      String method,
      String reference,
      Instant paidAt
  ) {
    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4, 36, 36, 48, 36);
    try {
      com.lowagie.text.pdf.PdfWriter.getInstance(document, outputStream);
      document.open();

      Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
      Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
      Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 11);

      Paragraph title = new Paragraph("Payment Receipt", titleFont);
      title.setAlignment(Element.ALIGN_CENTER);
      title.setSpacingAfter(10f);
      document.add(title);

      document.add(new Paragraph("School: " + safeText(schoolName), bodyFont));
      document.add(new Paragraph("Receipt number: RECEIPT-" + safeText(paymentId), bodyFont));
      document.add(new Paragraph("Date: " + DATE_FORMATTER.format(paidAt), bodyFont));
      document.add(new Paragraph(" ", bodyFont));

      document.add(new Paragraph("Payment information", sectionFont));
      document.add(new Paragraph("Amount: " + amount(paymentAmount, currency), bodyFont));
      document.add(new Paragraph("Method: " + safeText(method), bodyFont));
      document.add(new Paragraph("Reference: " + safeText(reference), bodyFont));
      document.add(new Paragraph("Paid at: " + DATE_FORMATTER.format(paidAt), bodyFont));
      document.add(new Paragraph(" ", bodyFont));

      document.add(new Paragraph("Invoice information", sectionFont));
      document.add(new Paragraph("Student: " + safeText(studentId), bodyFont));
      document.add(new Paragraph("Fee plan: " + safeText(feePlanName), bodyFont));
      document.add(new Paragraph("Invoice total: " + amount(invoiceAmount, currency), bodyFont));

      document.close();
      return outputStream.toByteArray();
    } catch (Exception ex) {
      throw new IllegalStateException("Unable to generate receipt PDF", ex);
    } finally {
      if (document.isOpen()) {
        document.close();
      }
    }
  }

  private String amount(BigDecimal value, String currency) {
    if (value == null) {
      return "N/A";
    }
    return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + " " + safeText(currency);
  }

  private String safeText(String value) {
    return value == null || value.isBlank() ? "-" : value;
  }
}
