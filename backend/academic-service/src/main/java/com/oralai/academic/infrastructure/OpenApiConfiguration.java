package com.oralai.academic.infrastructure;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {
    @Bean
    OpenAPI academicOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ORALAI Academic Service API")
                        .version("v1")
                        .description("Subject and question APIs use granular action permissions with legacy manage-permission compatibility. Lecturers are restricted to assigned subjects; resource services independently validate JWTs."))
                .components(new Components().addSecuritySchemes(
                        "bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    @Bean
    GlobalOpenApiCustomizer academicErrorResponses() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents().addSchemas("ApiError", apiErrorSchema());
            openApi.getPaths().values().forEach(path -> {
                path.readOperations().forEach(operation -> addErrorResponses(operation, false));
                if (path.getPost() != null) {
                    markCreated(path.getPost());
                }
            });
        };
    }

    private static void addErrorResponses(Operation operation, boolean upstreamErrors) {
        ApiResponses responses = operation.getResponses();
        addErrorResponse(responses, "400", "Invalid request");
        addErrorResponse(responses, "401", "Unauthenticated");
        addErrorResponse(responses, "403", "Forbidden");
        addErrorResponse(responses, "404", "Resource not found");
        addErrorResponse(responses, "409", "Conflict");
        if (upstreamErrors) {
            addErrorResponse(responses, "503", "Required service unavailable");
            addErrorResponse(responses, "504", "Required service timed out");
        }
    }

    private static void addErrorResponse(ApiResponses responses, String status, String description) {
        responses.putIfAbsent(status, new ApiResponse()
                .description(description)
                .content(new Content().addMediaType("application/json", new MediaType()
                                .schema(new ObjectSchema().$ref("#/components/schemas/ApiError")))));
    }

    private static void markCreated(Operation operation) {
        ApiResponses responses = operation.getResponses();
        ApiResponse created = responses.remove("200");
        if (created == null) {
            created = new ApiResponse();
        }
        created.setDescription("Created");
        responses.put("201", created);
    }

    private static ObjectSchema apiErrorSchema() {
        ObjectSchema fieldError = new ObjectSchema();
        fieldError.addProperty("field", new StringSchema());
        fieldError.addProperty("message", new StringSchema());
        ObjectSchema apiError = new ObjectSchema();
        apiError.addProperty("success", new BooleanSchema()._default(false));
        apiError.addProperty("message", new StringSchema());
        apiError.addProperty("code", new StringSchema());
        apiError.addProperty("errors", new ArraySchema().items(fieldError));
        apiError.addProperty("timestamp", new StringSchema().format("date-time"));
        return apiError;
    }
}
