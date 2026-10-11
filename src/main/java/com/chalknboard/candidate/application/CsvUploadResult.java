package com.chalknboard.candidate.application;

import java.util.List;

/**
 * Outcome of a bulk upload. Unlike question import this is not all-or-nothing: duplicates already
 * registered are skipped and reported, while genuinely malformed rows are listed as errors.
 */
public record CsvUploadResult(int registered, int skipped, List<String> errors) {

    public CsvUploadResult {
        errors = List.copyOf(errors);
    }

    public static CsvUploadResult of(int registered, int skipped, List<String> errors) {
        return new CsvUploadResult(registered, skipped, errors);
    }
}
