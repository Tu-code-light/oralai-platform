package com.oralai.identity.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.oralai.identity.domain.model.PermissionCode;
import com.oralai.identity.domain.model.RoleCode;
import org.junit.jupiter.api.Test;

class AuthorizationPolicyTest {
    @Test
    void adminGetsAllKnownPermissions() {
        assertEquals(
                AuthorizationPolicy.allPermissions(),
                AuthorizationPolicy.defaultsFor(RoleCode.ADMIN));
    }

    @Test
    void candidateGetsOnlyCandidateOperations() {
        var candidatePermissions = AuthorizationPolicy.defaultsFor(RoleCode.CANDIDATE);

        assertTrue(candidatePermissions.contains(PermissionCode.SUBMISSION_CREATE.name()));
        assertTrue(candidatePermissions.contains(PermissionCode.SUBMISSION_SUBMIT.name()));
        assertTrue(candidatePermissions.contains(PermissionCode.SCORE_READ_OWN.name()));
        assertTrue(candidatePermissions.contains(PermissionCode.EXAM_READ.name()));
        assertFalse(candidatePermissions.contains(PermissionCode.USER_CREATE.name()));
        assertFalse(candidatePermissions.contains(PermissionCode.EXAM_CREATE.name()));
    }

    @Test
    void lecturerAndExamOfficerPermissionsRemainWithinTheirResponsibilities() {
        var lecturerPermissions = AuthorizationPolicy.defaultsFor(RoleCode.LECTURER);
        var examOfficerPermissions = AuthorizationPolicy.defaultsFor(RoleCode.EXAM_OFFICER);

        assertTrue(lecturerPermissions.contains(PermissionCode.QUESTION_UPDATE.name()));
        assertTrue(lecturerPermissions.contains(PermissionCode.LO_CREATE.name()));
        assertFalse(lecturerPermissions.contains(PermissionCode.EXAM_CREATE.name()));
        assertTrue(examOfficerPermissions.contains(PermissionCode.EXAM_ASSIGN.name()));
        assertFalse(examOfficerPermissions.contains(PermissionCode.USER_DISABLE.name()));
    }
}
