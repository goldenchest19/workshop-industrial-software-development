package ru.mipt.baseapp.web;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import ru.mipt.baseapp.config.AppProperties;
import ru.mipt.baseapp.service.LogFileService;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping
public class AppController {

    private static final Logger log = LoggerFactory.getLogger(AppController.class);

    private final AppProperties appProperties;
    private final LogFileService logFileService;

    public AppController(AppProperties appProperties, LogFileService logFileService) {
        this.appProperties = appProperties;
        this.logFileService = logFileService;
    }

    @GetMapping("/")
    public String welcome() {
        return appProperties.welcomeMessage();
    }

    @GetMapping("/status")
    public Map<String, String> status() {
        return Map.of(
                "status", "ok",
                "pod", System.getenv("HOSTNAME")
        );
    }

    @PostMapping("/log")
    public Map<String, String> log(@Valid @RequestBody LogRequest request) throws IOException {
        log.info(request.message());
        return Map.of("status", "logged");
    }

    @GetMapping(value = "/logs", produces = MediaType.TEXT_PLAIN_VALUE)
    public String logs() throws IOException {
        return logFileService.readAll();
    }
}
