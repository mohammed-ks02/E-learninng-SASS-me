package com.school.sis.repository;

import com.school.sis.domain.Student;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, String> {
  Optional<Student> findByTenantIdAndAdmissionId(String tenantId, String admissionId);

  Optional<Student> findByTenantIdAndId(String tenantId, String id);
}
