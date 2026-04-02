package ru.mipt.baseapp.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

@Service
public class LogFileService {

    private final Path logFilePath;

    public LogFileService(@Value("${logging.file.name:./app/logs/app.log}") String logFileName) {
        this.logFilePath = Path.of(logFileName);
    }

    public String readAll() throws IOException {
        if (Files.notExists(logFilePath)) {
            return "";
        }

        return Files.readString(logFilePath, StandardCharsets.UTF_8);
    }
}
