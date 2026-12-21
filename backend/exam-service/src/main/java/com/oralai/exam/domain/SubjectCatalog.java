package com.oralai.exam.domain;

import java.util.UUID;

public interface SubjectCatalog {
    void requireExists(UUID subjectId);
}
