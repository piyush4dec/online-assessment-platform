package com.chalknboard.shared.domain;

import java.util.Map;

/** Outbound port for asynchronous work. Implemented by Redis Streams in shared/infra. */
public interface JobQueue {

    void enqueue(JobType type, Map<String, String> payload);

    enum Stream {
        NOTIFICATIONS("chalknboard:jobs:notifications"),
        RESULTS("chalknboard:jobs:results"),
        REPORTS("chalknboard:jobs:reports");

        private final String key;

        Stream(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }
    }

    enum JobType {
        SEND_INVITATION_BATCH(Stream.NOTIFICATIONS),
        SEND_REMINDER_BATCH(Stream.NOTIFICATIONS),
        SEND_RECOVERY_EMAIL(Stream.NOTIFICATIONS),
        SEND_PASSWORD_RESET(Stream.NOTIFICATIONS),
        SEND_FORCE_CLOSE_EMAIL(Stream.NOTIFICATIONS),
        COMPUTE_RESULTS(Stream.RESULTS),
        LOG_ACTIVITY_EVENT(Stream.RESULTS),
        GENERATE_REPORT_CSV(Stream.REPORTS),
        GENERATE_REPORT_PDF(Stream.REPORTS),
        UPLOAD_REPORT_TO_S3(Stream.REPORTS);

        private final Stream stream;

        JobType(Stream stream) {
            this.stream = stream;
        }

        public Stream stream() {
            return stream;
        }
    }
}
