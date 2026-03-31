package ru.mipt.baseapp.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import ru.mipt.baseapp.config.AppProperties;
import ru.mipt.baseapp.service.LogFileService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
@Tag(name = "Custom App", description = "Endpoints for checking status and working with logs")
public class AppController {

    private static final Logger log = LoggerFactory.getLogger(AppController.class);

    private final AppProperties appProperties;
    private final LogFileService logFileService;

    public AppController(AppProperties appProperties, LogFileService logFileService) {
        this.appProperties = appProperties;
        this.logFileService = logFileService;
    }

    @GetMapping("/")
//    @Operation(summary = "Welcome endpoint", description = "Returns the configured welcome message")
    public String welcome() {
        return appProperties.welcomeMessage();
    }

    @GetMapping("/status")
//    @Operation(summary = "Application status", description = "Returns a health-style status payload")
    public Map<String, String> status() {
        return Map.of("status", "ok");
    }

    @PostMapping("/log")
//    @Operation(
//            summary = "Append a log record",
//            description = "Accepts a JSON body and appends the message to /app/logs/app.log",
//            responses = {
//                    @ApiResponse(responseCode = "200", description = "Message logged successfully"),
//                    @ApiResponse(
//                            responseCode = "400",
//                            description = "Validation error",
//                            content = @Content(
//                                    mediaType = MediaType.APPLICATION_JSON_VALUE,
//                                    schema = @Schema(example = "{\"error\":\"message must not be blank\"}")
//                            )
//                    )
//            }
//    )
    public Map<String, String> log(@Valid @RequestBody LogRequest request) throws IOException {
        log.info(request.message());
        return Map.of("status", "logged");
    }

    @GetMapping(value = "/logs", produces = MediaType.TEXT_PLAIN_VALUE)
//    @Operation(
//            summary = "Read collected logs",
//            description = "Returns the current contents of /app/logs/app.log",
//            responses = @ApiResponse(
//                    responseCode = "200",
//                    description = "Plain-text log contents",
//                    content = @Content(
//                            mediaType = MediaType.TEXT_PLAIN_VALUE,
//                            examples = @ExampleObject(value = "2026-03-29T12:00:00Z some log")
//                    )
//            )
//    )
    public String logs() throws IOException {
        return logFileService.readAll();
    }
}
