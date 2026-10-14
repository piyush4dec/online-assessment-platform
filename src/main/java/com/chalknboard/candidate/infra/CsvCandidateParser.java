package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.application.AddCandidateCommand;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.infra.Csv;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Parses the candidate-roster CSV template. Columns are matched by header name, so order is free.
 * Required: first_name, last_name, email. Optional: roll_number, section.
 */
final class CsvCandidateParser {

    static final String TEMPLATE = String.join(",", "first_name", "last_name", "email", "roll_number", "section")
            + "\n" + "Asha,Rao,asha@example.com,CS-01,A\n"
            + "Bilal,Khan,bilal@example.com,CS-02,B\n";

    private static final List<String> REQUIRED = List.of("first_name", "last_name", "email");

    record Parsed(List<AddCandidateCommand> candidates, List<String> rowErrors) {
    }

    private CsvCandidateParser() {
    }

    static Parsed parse(String csv) {
        if (csv == null || csv.isBlank()) {
            throw new BusinessRuleException("CSV_PARSE_ERROR", "The file is empty");
        }
        List<String> lines = csv.lines().filter(l -> !l.isBlank()).toList();
        Map<String, Integer> columns = headerIndex(Csv.splitLine(lines.get(0)));

        List<AddCandidateCommand> candidates = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            try {
                candidates.add(toCommand(Csv.splitLine(lines.get(i)), columns));
            } catch (BusinessRuleException invalid) {
                errors.add("Row " + (i + 1) + ": " + invalid.code());
            }
        }
        if (candidates.isEmpty() && errors.isEmpty()) {
            throw new BusinessRuleException("CSV_PARSE_ERROR", "The file has no candidate rows");
        }
        return new Parsed(candidates, errors);
    }

    private static Map<String, Integer> headerIndex(List<String> header) {
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            columns.put(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        for (String required : REQUIRED) {
            if (!columns.containsKey(required)) {
                throw new BusinessRuleException("CSV_PARSE_ERROR", "Missing required column: " + required);
            }
        }
        return columns;
    }

    private static AddCandidateCommand toCommand(List<String> cells, Map<String, Integer> columns) {
        String first = required(cells, columns, "first_name");
        String last = required(cells, columns, "last_name");
        String email = required(cells, columns, "email");
        return new AddCandidateCommand(first, last, email,
                value(cells, columns, "roll_number"), value(cells, columns, "section"));
    }

    private static String required(List<String> cells, Map<String, Integer> columns, String name) {
        String found = value(cells, columns, name);
        if (found == null) {
            throw new BusinessRuleException("CSV_MISSING_FIELD", "Missing value for " + name);
        }
        return found;
    }

    private static @Nullable String value(List<String> cells, Map<String, Integer> columns, String name) {
        Integer index = columns.get(name);
        if (index == null || index >= cells.size()) {
            return null;
        }
        String raw = cells.get(index).trim();
        return raw.isEmpty() ? null : raw;
    }
}
