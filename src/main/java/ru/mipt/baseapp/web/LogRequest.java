package ru.mipt.baseapp.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LogRequest(
        @Schema(description = "Log message to append to app.log", example = "some log")
        @NotBlank(message = "message must not be blank")
        String message
) {
}
