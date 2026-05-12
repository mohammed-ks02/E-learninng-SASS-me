package com.school.learning.repository;

import com.school.learning.domain.Grade;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GradeRepository extends JpaRepository<Grade, String> {
  Optional<Grade> findByTenantIdAndAssessmentIdAndStudentId(String tenantId, String assessmentId, String studentId);

  List<Grade> findAllByTenantIdAndAssessmentIdAndStudentIdIn(
      String tenantId,
      String assessmentId,
      Collection<String> studentIds
  );

  Page<Grade> findAllByTenantIdAndAssessmentId(String tenantId, String assessmentId, Pageable pageable);

  @Query("""
      select a.subjectId as subjectId, a.coefficient as coefficient, g.score as score
      from Grade g
      join g.assessment a
      where g.tenantId = :tenantId
        and g.studentId = :studentId
        and a.academicYearId = :academicYearId
        and a.published = true
        and g.score is not null
      order by a.subjectId asc, a.assessmentDate asc, g.id asc
      """)
  List<PublishedGradeView> findPublishedGradesByStudentIdAndAcademicYearId(
      @Param("tenantId") String tenantId,
      @Param("studentId") String studentId,
      @Param("academicYearId") String academicYearId
  );

  interface PublishedGradeView {
    String getSubjectId();

    BigDecimal getCoefficient();

    BigDecimal getScore();
  }
}
