package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalReportStorageTest {

    @TempDir
    Path dir;

    @Test
    void writesTheCsvAndReturnsAUrl() throws Exception {
        UUID jobId = UUID.randomUUID();
        LocalReportStorage storage = new LocalReportStorage(dir, "http://localhost:8080/reports");

        String url = storage.store(jobId, "a,b\n1,2\n");

        assertThat(url).isEqualTo("http://localhost:8080/reports/" + jobId + ".csv");
        assertThat(Files.readString(dir.resolve(jobId + ".csv"))).isEqualTo("a,b\n1,2\n");
    }

    @Test
    void createsTheBaseDirectoryOnDemand() {
        Path nested = dir.resolve("nested/deeper");
        LocalReportStorage storage = new LocalReportStorage(nested, "http://x");

        storage.store(UUID.randomUUID(), "hi");

        assertThat(nested).exists();
    }
}
