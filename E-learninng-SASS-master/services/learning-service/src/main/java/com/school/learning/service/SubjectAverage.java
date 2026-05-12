package com.school.learning.service;

import java.math.BigDecimal;

public record SubjectAverage(
    String subjectId,
    BigDecimal average,
    BigDecimal coefficient
) {
}
