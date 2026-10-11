package com.chalknboard.result.infra;

import com.chalknboard.result.domain.ReportStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Development/default {@link ReportStorage}: writes the CSV to a local directory and returns a URL
 * under the configured public base. A production deployment swaps in an S3 adapter.
 */
class LocalReportStorage implements ReportStorage {

    private final Path baseDir;
    private final String publicBaseUrl;

    LocalReportStorage(Path baseDir, String publicBaseUrl) {
        this.baseDir = baseDir;
        this.publicBaseUrl = publicBaseUrl;
    }

    @Override
    public String store(UUID jobId, String content) {
        try {
            Files.createDirectories(baseDir);
            Path file = baseDir.resolve(jobId + ".csv");
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return publicBaseUrl + "/" + file.getFileName();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to store report " + jobId, ex);
        }
    }
}
