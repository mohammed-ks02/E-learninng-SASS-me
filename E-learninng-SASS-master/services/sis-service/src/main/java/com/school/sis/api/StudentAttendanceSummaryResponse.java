package com.school.sis.api;

import java.util.List;

public record StudentAttendanceSummaryResponse(
    String studentId,
    String tenantId,
    long totalRecords,
    long presentCount,
    long absentCount,
    long lateCount,
    long excusedCount,
    long absentLast30Days,
    List<AttendanceRecordResponse> recentRecords
) {
}
