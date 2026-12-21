package com.oralai.academic.presentation;

import com.oralai.academic.application.LearningOutcomeService;
import com.oralai.academic.application.ResourceActor;
import com.oralai.academic.domain.LearningOutcome;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@Tag(name = "Learning outcomes", description = "Learning outcomes scoped to an existing subject")
@SecurityRequirement(name = "bearerAuth")
public class LearningOutcomeController {
    private final LearningOutcomeService service;

    public LearningOutcomeController(LearningOutcomeService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/subjects/{subjectId}/learning-outcomes")
    @Operation(
            summary = "Create a learning outcome",
            description = "Requires LO_CREATE and administrator or assigned-lecturer scope. Level is an opaque project-defined value; no taxonomy is currently prescribed.")
    public ResponseEntity<ApiSuccess<LearningOutcomeResponse>> create(
            @PathVariable UUID subjectId,
            @Valid @RequestBody LearningOutcomeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        LearningOutcome outcome = service.create(
                subjectId, request.code(), request.title(), request.description(), request.level(), actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/learning-outcomes/" + outcome.id()))
                .body(ApiSuccess.of(LearningOutcomeResponse.from(outcome)));
    }

    @GetMapping("/api/v1/subjects/{subjectId}/learning-outcomes")
    @Operation(summary = "List subject learning outcomes", description = "Requires LO_READ.")
    public ApiSuccess<PageData<LearningOutcomeResponse>> list(
            @PathVariable UUID subjectId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiSuccess.of(PageData.from(
                service.list(subjectId, page, size, sortBy, direction, actor(jwt))
                        .map(LearningOutcomeResponse::from)));
    }

    @GetMapping("/api/v1/learning-outcomes/{id}")
    @Operation(summary = "Get a learning outcome", description = "Requires LO_READ and assigned-subject scope for lecturers.")
    public ApiSuccess<LearningOutcomeResponse> get(
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ApiSuccess.of(LearningOutcomeResponse.from(service.get(id, actor(jwt))));
    }

    @PatchMapping("/api/v1/learning-outcomes/{id}")
    @Operation(summary = "Update a learning outcome", description = "Requires LO_UPDATE and administrator or assigned-lecturer scope.")
    public ApiSuccess<LearningOutcomeResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody PatchLearningOutcomeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (request.isEmpty()) {
            throw new IllegalArgumentException("At least one field must be supplied");
        }
        return ApiSuccess.of(LearningOutcomeResponse.from(service.update(
                id, request.code(), request.title(), request.description(),
                request.level(), request.isActive(), actor(jwt))));
    }

    @DeleteMapping("/api/v1/learning-outcomes/{id}")
    @Operation(summary = "Delete a learning outcome", description = "Requires LO_DELETE; deletion is blocked while questions reference it.")
    public ApiSuccess<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, actor(jwt));
        return ApiSuccess.of(null);
    }

    private static ResourceActor actor(Jwt jwt) {
        return ResourceActor.fromClaims(
                jwt.getSubject(), jwt.getClaims().get("roles"), jwt.getClaims().get("token_type"));
    }
}
