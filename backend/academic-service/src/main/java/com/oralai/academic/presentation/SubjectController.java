package com.oralai.academic.presentation;

import com.oralai.academic.application.SubjectService;
import com.oralai.academic.application.ResourceActor;
import com.oralai.academic.domain.Subject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/subjects")
@Tag(name = "Subjects", description = "Subject catalog management")
@SecurityRequirement(name = "bearerAuth")
public class SubjectController {
    private final SubjectService service;

    public SubjectController(SubjectService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Create a subject",
            description = "Requires SUBJECT_CREATE or legacy SUBJECT_MANAGE. Lecturer-created subjects are assigned to their creator.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(
                            name = "subject",
                            value = "{\"code\":\"BIO101\",\"name\":\"Biology\",\"description\":\"Introductory biology\",\"isActive\":true}"))))
    public ResponseEntity<ApiSuccess<SubjectResponse>> create(
            @Valid @RequestBody SubjectRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        Subject subject = service.create(
                request.code(), request.name(), request.description(),
                request.isActive() == null || request.isActive(), actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/subjects/" + subject.id()))
                .body(ApiSuccess.of(SubjectResponse.from(subject)));
    }

    @GetMapping
    @Operation(summary = "List subjects", description = "Requires the SUBJECT_READ permission.")
    public ApiSuccess<PageData<SubjectResponse>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @AuthenticationPrincipal Jwt jwt) {
        var result = service.list(page, size, sortBy, direction, actor(jwt));
        return ApiSuccess.of(PageData.from(result.map(SubjectResponse::from)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a subject")
    public ApiSuccess<SubjectResponse> get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ApiSuccess.of(SubjectResponse.from(service.get(id, actor(jwt))));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update a subject", description = "Requires SUBJECT_UPDATE or legacy SUBJECT_MANAGE and administrator/assigned-lecturer scope.")
    public ApiSuccess<SubjectResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody PatchSubjectRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (request.isEmpty()) {
            throw new IllegalArgumentException("At least one field must be supplied");
        }
        return ApiSuccess.of(SubjectResponse.from(service.update(
                id, request.code(), request.name(), request.description(), request.isActive(), actor(jwt))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a subject", description = "Requires SUBJECT_DELETE or legacy SUBJECT_MANAGE and administrator/assigned-lecturer scope. Deletion is rejected while questions reference it.")
    public ApiSuccess<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, actor(jwt));
        return ApiSuccess.of(null);
    }

    @PutMapping("/{id}/lecturers/{lecturerId}")
    @Operation(summary = "Assign a lecturer to a subject", description = "Requires SUBJECT_ASSIGN (administrator only).")
    public ApiSuccess<Void> assignLecturer(
            @PathVariable UUID id,
            @PathVariable UUID lecturerId,
            @AuthenticationPrincipal Jwt jwt) {
        service.assignLecturer(id, lecturerId, actor(jwt));
        return ApiSuccess.of(null);
    }

    private static ResourceActor actor(Jwt jwt) {
        return ResourceActor.fromClaims(
                jwt.getSubject(), jwt.getClaims().get("roles"), jwt.getClaims().get("token_type"));
    }
}
