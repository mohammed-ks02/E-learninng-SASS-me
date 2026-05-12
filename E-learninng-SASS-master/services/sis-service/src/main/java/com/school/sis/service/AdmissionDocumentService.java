package com.school.sis.service;

import com.school.sis.api.AdmissionDocumentRequest;
import com.school.sis.api.AdmissionDocumentResponse;
import com.school.sis.api.PageResponse;
import com.school.sis.domain.AdmissionApplication;
import com.school.sis.domain.AdmissionDocument;
import com.school.sis.repository.AdmissionDocumentRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdmissionDocumentService {
  private final AdmissionService admissionService;
  private final AdmissionDocumentRepository admissionDocumentRepository;

  public AdmissionDocumentService(
      AdmissionService admissionService,
      AdmissionDocumentRepository admissionDocumentRepository
  ) {
    this.admissionService = admissionService;
    this.admissionDocumentRepository = admissionDocumentRepository;
  }

  @Transactional
  public AdmissionDocumentResponse addDocument(String admissionId, AdmissionDocumentRequest request) {
    AdmissionApplication admission = admissionService.requireReadableAdmission(admissionId);
    AdmissionDocument document = admissionDocumentRepository.save(
        AdmissionDocument.create(
            admission.getTenantId(),
            admission.getId(),
            request.documentType(),
            request.mediaId()
        )
    );
    return AdmissionDocumentResponse.from(document);
  }

  @Transactional(readOnly = true)
  public PageResponse<AdmissionDocumentResponse> listDocuments(String admissionId, int page, int size) {
    AdmissionApplication admission = admissionService.requireReadableAdmission(admissionId);
    validatePage(page, size);
    return PageResponse.from(
        admissionDocumentRepository.findAllByTenantIdAndAdmissionId(
            admission.getTenantId(),
            admission.getId(),
            PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "uploadedAt"))
        ),
        AdmissionDocumentResponse::from
    );
  }

  private void validatePage(int page, int size) {
    if (page < 0) {
      throw new com.school.core.error.DomainException(
          com.school.core.error.ErrorCode.BAD_REQUEST,
          "page must be >= 0",
          List.of(com.school.core.error.ValidationError.of("page", "page must be >= 0"))
      );
    }
    if (size <= 0 || size > 100) {
      throw new com.school.core.error.DomainException(
          com.school.core.error.ErrorCode.BAD_REQUEST,
          "size must be between 1 and 100",
          List.of(com.school.core.error.ValidationError.of("size", "size must be between 1 and 100"))
      );
    }
  }
}
