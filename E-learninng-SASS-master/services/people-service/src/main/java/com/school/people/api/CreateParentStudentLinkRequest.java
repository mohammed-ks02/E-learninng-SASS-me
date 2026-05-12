package com.school.people.api;

import jakarta.validation.constraints.Size;

public record CreateParentStudentLinkRequest(
    @Size(max = 50, message = "relationship must not exceed 50 characters") String relationship
) {
}
