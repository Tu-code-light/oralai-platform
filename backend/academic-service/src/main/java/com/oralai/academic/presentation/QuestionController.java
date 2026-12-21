package com.oralai.academic.presentation;

import com.oralai.academic.application.QuestionService;
import com.oralai.academic.application.ResourceActor;
import com.oralai.academic.domain.Difficulty;
import com.oralai.academic.domain.Question;
import com.oralai.academic.domain.QuestionType;
import com.oralai.academic.domain.QuestionStatus;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/questions")
@Tag(name = "Questions", description = "Question bank management")
@SecurityRequirement(name = "bearerAuth")
public class QuestionController {
    private final QuestionService service;

    public QuestionController(QuestionService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Create a question",
            description = "Requires QUESTION_CREATE or legacy QUESTION_MANAGE, an existing subject, and administrator/assigned-lecturer scope.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(
                            name = "open-ended question",
                            value = "{\"subjectId\":\"6b20df76-e1f2-4c45-87b4-40f695dfbf24\",\"content\":\"Explain the water cycle\",\"questionType\":\"OPEN_ENDED\",\"difficulty\":\"EASY\",\"points\":2.0,\"learningOutcomeIds\":[]}"))))
    public ResponseEntity<ApiSuccess<QuestionResponse>> create(
            @Valid @RequestBody QuestionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        Question question = service.create(
                request.subjectId(), request.content(), request.questionType(),
                request.difficulty(), request.points(), request.learningOutcomeIds(), actor(jwt));
        return ResponseEntity.created(URI.create("/api/v1/questions/" + question.id()))
                .body(ApiSuccess.of(QuestionResponse.from(question)));
    }

    @GetMapping
    @Operation(summary = "Search questions", description = "Requires QUESTION_READ.")
    public ApiSuccess<PageData<QuestionResponse>> list(
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) QuestionType questionType,
            @RequestParam(required = false) QuestionStatus status,
            @RequestParam(required = false) UUID learningOutcomeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @AuthenticationPrincipal Jwt jwt) {
        var result = service.list(
                subjectId, difficulty, questionType, status, learningOutcomeId,
                keyword, page, size, sortBy, direction, actor(jwt));
        return ApiSuccess.of(PageData.from(result.map(QuestionResponse::from)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a question", description = "Requires QUESTION_READ; lecturers can read questions only in assigned subjects.")
    public ApiSuccess<QuestionResponse> get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ApiSuccess.of(QuestionResponse.from(service.get(id, actor(jwt))));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update a question", description = "Requires QUESTION_UPDATE or legacy QUESTION_MANAGE and administrator/assigned-lecturer scope.")
    public ApiSuccess<QuestionResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody PatchQuestionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        if (request.isEmpty()) {
            throw new IllegalArgumentException("At least one field must be supplied");
        }
        return ApiSuccess.of(QuestionResponse.from(service.update(
                id, request.subjectId(), request.content(), request.questionType(),
                request.difficulty(), request.points(), request.status(),
                request.learningOutcomeIds(), actor(jwt))));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a question", description = "Requires QUESTION_DELETE or legacy QUESTION_MANAGE and administrator/assigned-lecturer scope.")
    public ApiSuccess<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, actor(jwt));
        return ApiSuccess.of(null);
    }

    private static ResourceActor actor(Jwt jwt) {
        return ResourceActor.fromClaims(
                jwt.getSubject(), jwt.getClaims().get("roles"), jwt.getClaims().get("token_type"));
    }
}
