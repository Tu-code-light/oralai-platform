package com.oralai.academic.presentation;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PatchLearningOutcomeRequest(
        @Pattern(regexp = ".*\\S.*") @Size(max = 50) String code,
        @Pattern(regexp = ".*\\S.*") @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @Pattern(regexp = ".*\\S.*") @Size(max = 64) String level,
        Boolean isActive) {
    public boolean isEmpty() {
        return code == null && title == null && description == null
                && level == null && isActive == null;
    }
}
