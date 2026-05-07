package com.sentinews.service;

import com.sentinews.dto.AuditLogResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class AuditLogService {

    private static final int MAX_LIMIT = 1000;

    @Value("${app.audit.log-dir:logs}")
    private String logDir;

    @Value("${spring.application.name:sentinews}")
    private String appName;

    public AuditLogResponse readAuditLog(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), MAX_LIMIT);
        Path path = Paths.get(logDir, appName + "-audit.log");
        Path absolutePath = path.toAbsolutePath();

        if (!Files.exists(path)) {
            return AuditLogResponse.builder()
                    .filePath(absolutePath.toString())
                    .lastModified(null)
                    .lines(List.of())
                    .build();
        }

        try {
            Instant lastModified = Files.getLastModifiedTime(path).toInstant();
            List<String> lines = tail(path, safeLimit);
            return AuditLogResponse.builder()
                    .filePath(absolutePath.toString())
                    .lastModified(lastModified)
                    .lines(lines)
                    .build();
        } catch (IOException ex) {
            throw new RuntimeException("Failed to read audit log file.", ex);
        }
    }

    private List<String> tail(Path path, int limit) throws IOException {
        List<String> lines = new ArrayList<>(limit);
        try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r")) {
            long length = raf.length();
            if (length == 0) {
                return List.of();
            }

            long pointer = length - 1;
            StringBuilder builder = new StringBuilder();
            while (pointer >= 0 && lines.size() < limit) {
                raf.seek(pointer);
                int read = raf.read();
                if (read == '\n') {
                    if (builder.length() > 0) {
                        lines.add(builder.reverse().toString());
                        builder.setLength(0);
                    }
                } else if (read != '\r') {
                    builder.append((char) read);
                }
                pointer--;
            }

            if (builder.length() > 0 && lines.size() < limit) {
                lines.add(builder.reverse().toString());
            }
        }

        Collections.reverse(lines);
        return lines;
    }
}
