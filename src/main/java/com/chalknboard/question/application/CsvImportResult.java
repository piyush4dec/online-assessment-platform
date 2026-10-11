package com.chalknboard.question.application;

import java.util.List;

/** Outcome of a bulk import. Import is all-or-nothing: when errors exist, nothing is saved. */
public record CsvImportResult(int imported, List<String> errors) {

    public static CsvImportResult success(int imported) {
        return new CsvImportResult(imported, List.of());
    }

    public static CsvImportResult rejected(List<String> errors) {
        return new CsvImportResult(0, List.copyOf(errors));
    }

    public boolean isSuccess() {
        return errors.isEmpty();
    }
}
