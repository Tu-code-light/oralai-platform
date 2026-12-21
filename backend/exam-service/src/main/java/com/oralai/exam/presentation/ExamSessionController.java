package com.oralai.exam.presentation;

import com.oralai.exam.application.ExamSessionService;
import com.oralai.exam.application.ExamActor;
import com.oralai.exam.domain.ExamSession;
import com.oralai.exam.domain.ExamStatus;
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
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
@RequestMapping("/api/v1/exam-sessions")
@Tag(name = "Exam Sessions", description = "Examination session scheduling and lifecycle management")
@SecurityRequirement(name = "bearerAuth")
public class ExamSessionController {
    private final ExamSessionService service;

    public ExamSessionController(ExamSessionService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Create an exam session",
            description = "Requires EXAM_CREATE or legacy EXAM_MANAGE; exam officers are assigned to sessions they create. Subject validation uses Academic Service.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(
                            name = "draft exam session",
                            value = "{\"subjectId\":\"6b20df76-e1f2-4c45-87b4-40f695dfbf24\",\"title\":\"Midterm\",\"startTime\":\"2030-01-02T10:00:00Z\",\"endTime\":\"2030-01-02T11:00:00Z\",\"durationMinutes\":60}"))))
    public ResponseEntity<ApiSuccess<ExamSessionResponse>> create(
            @Valid @RequestBody ExamSessionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        ExamSession session = service.create(
                request.subjectId(), request.title(), request.startTime(),
                request.endTime(), request.durationMinutes(), actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/exam-sessions/" + session.id()))
                .body(ApiSuccess.of(ExamSessionResponse.from(session)));
    }

    @GetMapping
    @Operation(summary = "List exam sessions", description = "Requires EXAM_READ.")
    public ApiSuccess<PageData<ExamSessionResponse>> list(
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) ExamStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @AuthenticationPrincipal Jwt jwt) {
        var result = service.list(subjectId, status, page, size, sortBy, direction, actor(jwt));
        return ApiSuccess.of(PageData.from(result.map(ExamSessionResponse::from)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an exam session", description = "Requires EXAM_READ and administrator, assigned-officer, or assigned-candidate scope.")
    public ApiSuccess<ExamSessionResponse> get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ApiSuccess.of(ExamSessionResponse.from(service.get(id, actor(jwt))));
    }

    @PatchMapping("/{id}")
    @Operation(
            summary = "Update an exam session",
            description = "Requires EXAM_UPDATE or legacy EXAM_MANAGE and administrator/assigned-officer scope. Status transitions: DRAFT to SCHEDULED or CANCELLED; SCHEDULED to IN_PROGRESS or CANCELLED; IN_PROGRESS to COMPLETED or CANCELLED.")
    public ApiSuccess<ExamSessionResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody PatchExamSessionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (request.isEmpty()) {
            throw new IllegalArgumentException("At least one field must be supplied");
        }
        return ApiSuccess.of(ExamSessionResponse.from(service.update(
                id, request.subjectId(), request.title(), request.startTime(), request.endTime(),
                request.durationMinutes(), request.status(), actor(jwt))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a draft exam session", description = "Requires EXAM_CANCEL or legacy EXAM_MANAGE and administrator/assigned-officer scope. Only DRAFT sessions may be deleted.")
    public ApiSuccess<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, actor(jwt));
        return ApiSuccess.of(null);
    }

    @PutMapping("/{id}/officers/{officerId}")
    @Operation(summary = "Assign an exam officer", description = "Requires EXAM_ASSIGN and administrator role.")
    public ApiSuccess<Void> assignOfficer(
            @PathVariable UUID id,
            @PathVariable UUID officerId,
            @AuthenticationPrincipal Jwt jwt) {
        service.assignOfficer(id, officerId, actor(jwt));
        return ApiSuccess.of(null);
    }

    @PutMapping("/{id}/candidates/{candidateId}")
    @Operation(summary = "Assign a candidate", description = "Requires EXAM_ASSIGN and access to the exam session.")
    public ApiSuccess<Void> assignCandidate(
            @PathVariable UUID id,
            @PathVariable UUID candidateId,
            @AuthenticationPrincipal Jwt jwt) {
        service.assignCandidate(id, candidateId, actor(jwt));
        return ApiSuccess.of(null);
    }

    private static ExamActor actor(Jwt jwt) {
        return ExamActor.fromClaims(jwt.getSubject(), jwt.getClaims().get("roles"));
    }
}
