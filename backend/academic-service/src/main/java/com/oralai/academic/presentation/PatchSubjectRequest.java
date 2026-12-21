package com.oralai.academic.presentation;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record PatchSubjectRequest(
        @Pattern(regexp = ".*\\S.*") @Size(max = 50) String code,
        @Pattern(regexp = ".*\\S.*") @Size(max = 150) String name,
        @Size(max = 1000) String description,
        Boolean isActive) {
    public boolean isEmpty() {
        return code == null && name == null && description == null && isActive == null;
    }
}
