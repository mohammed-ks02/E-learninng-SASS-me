package com.school.learning.api;

import com.school.core.paging.PageResult;
import com.school.learning.service.ReportCardService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/report-cards")
public class ReportCardController {
  private final ReportCardService reportCardService;

  public ReportCardController(ReportCardService reportCardService) {
    this.reportCardService = reportCardService;
  }

  @PostMapping("/generate")
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION')")
  public ResponseEntity<ReportCardResponse> generate(@Valid @RequestBody GenerateReportCardRequest request) {
    ReportCardResponse response = reportCardService.generateReportCard(request);
    URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/report-cards/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('PARENT','TEACHER','SCHOOL_ADMIN','DIRECTION')")
  public PageResult<ReportCardResponse> listReportCards(
      @RequestParam(required = false) String studentId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return reportCardService.listReportCards(studentId, page, size);
  }

  @GetMapping("/{id}/pdf")
  @PreAuthorize("hasAnyRole('PARENT','TEACHER','SCHOOL_ADMIN','DIRECTION')")
  public ReportCardPdfResponse getPdf(@PathVariable String id) {
    return reportCardService.getReportCardPdf(id);
  }

  @PostMapping("/{id}/publish")
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION')")
  public ReportCardResponse publish(@PathVariable String id) {
    return reportCardService.publishReportCard(id);
  }
}
