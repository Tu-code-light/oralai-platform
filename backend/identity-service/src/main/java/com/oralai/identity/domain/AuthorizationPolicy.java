package com.oralai.identity.domain;

import com.oralai.identity.domain.model.PermissionCode;
import com.oralai.identity.domain.model.RoleCode;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class AuthorizationPolicy {
    private static final Set<String> ALL_PERMISSIONS = Set.of(PermissionCode.values())
            .stream()
            .map(Enum::name)
            .collect(Collectors.toUnmodifiableSet());

    private static final Map<RoleCode, Set<String>> DEFAULTS = Map.of(
            RoleCode.ADMIN, ALL_PERMISSIONS,
            RoleCode.EXAM_OFFICER,
            codes(
                    PermissionCode.SUBJECT_READ,
                    PermissionCode.QUESTION_READ,
                    PermissionCode.EXAM_READ,
                    PermissionCode.EXAM_MANAGE,
                    PermissionCode.EXAM_CREATE,
                    PermissionCode.EXAM_UPDATE,
                    PermissionCode.EXAM_START,
                    PermissionCode.EXAM_CANCEL,
                    PermissionCode.EXAM_ASSIGN),
            RoleCode.LECTURER,
            codes(
                    PermissionCode.SUBJECT_READ,
                    PermissionCode.SUBJECT_MANAGE,
                    PermissionCode.SUBJECT_CREATE,
                    PermissionCode.SUBJECT_UPDATE,
                    PermissionCode.SUBJECT_DELETE,
                    PermissionCode.QUESTION_READ,
                    PermissionCode.QUESTION_MANAGE,
                    PermissionCode.QUESTION_CREATE,
                    PermissionCode.QUESTION_UPDATE,
                    PermissionCode.QUESTION_DELETE,
                    PermissionCode.LO_READ,
                    PermissionCode.LO_CREATE,
                    PermissionCode.LO_UPDATE,
                    PermissionCode.LO_DELETE,
                    PermissionCode.SCORE_MANAGE,
                    PermissionCode.SCORE_GRADE),
            RoleCode.CANDIDATE,
            codes(
                    PermissionCode.EXAM_READ,
                    PermissionCode.SUBMISSION_CREATE,
                    PermissionCode.SUBMISSION_READ_OWN,
                    PermissionCode.SUBMISSION_READ,
                    PermissionCode.SUBMISSION_UPLOAD,
                    PermissionCode.SUBMISSION_SUBMIT,
                    PermissionCode.SCORE_READ_OWN,
                    PermissionCode.SCORE_READ));

    private AuthorizationPolicy() {
    }

    public static Set<String> defaultsFor(RoleCode role) {
        return DEFAULTS.get(role);
    }

    public static Set<String> allPermissions() {
        return ALL_PERMISSIONS;
    }

    private static Set<String> codes(PermissionCode... permissions) {
        return java.util.Arrays.stream(permissions)
                .map(Enum::name)
                .collect(Collectors.toUnmodifiableSet());
    }
}
