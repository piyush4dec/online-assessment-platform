package com.chalknboard.question.infra;

import com.chalknboard.question.application.OptionCommand;
import com.chalknboard.question.application.QuestionCommand;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.QuestionType;
import com.chalknboard.shared.infra.Csv;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Parses the question-bank CSV template. Columns are matched by header name, so order is free.
 * Quoted fields with embedded commas are supported; embedded newlines are not.
 *
 * <p>Required: question_text, question_type, option_a, option_b, correct_answers.
 * Optional: option_c … option_f, time_limit_secs, marks.
 */
final class CsvQuestionParser {

    static final String TEMPLATE = String.join(",",
            "question_text", "question_type", "option_a", "option_b", "option_c", "option_d",
            "option_e", "option_f", "correct_answers", "time_limit_secs", "marks") + "\n"
            + "\"What is 2 + 2?\",MCQ_SINGLE,3,4,5,6,,,B,60,1\n"
            + "\"Pick the primes\",MCQ_MULTI,2,4,5,9,,,A|C,,\n"
            + "\"The sky is blue\",TRUE_FALSE,True,False,,,,,A,,\n";

    private static final List<String> REQUIRED = List.of(
            "question_text", "question_type", "option_a", "option_b", "correct_answers");
    private static final List<String> OPTION_COLUMNS = List.of(
            "option_a", "option_b", "option_c", "option_d", "option_e", "option_f");

    record Parsed(List<QuestionCommand> questions, List<String> rowErrors) {
    }

    private CsvQuestionParser() {
    }

    static Parsed parse(String csv) {
        if (csv == null || csv.isBlank()) {
            throw new BusinessRuleException("CSV_PARSE_ERROR", "The file is empty");
        }
        List<String> lines = csv.lines().filter(l -> !l.isBlank()).toList();
        Map<String, Integer> columns = headerIndex(splitLine(lines.get(0)));

        List<QuestionCommand> questions = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            try {
                questions.add(toCommand(splitLine(lines.get(i)), columns));
            } catch (BusinessRuleException | IllegalArgumentException invalid) {
                errors.add("Line " + (i + 1) + ": " + describe(invalid));
            }
        }
        if (questions.isEmpty() && errors.isEmpty()) {
            throw new BusinessRuleException("CSV_PARSE_ERROR", "The file has no question rows");
        }
        return new Parsed(questions, errors);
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

    private static QuestionCommand toCommand(List<String> cells, Map<String, Integer> columns) {
        String text = value(cells, columns, "question_text");
        if (text == null) {
            throw new BusinessRuleException("QUESTION_TEXT_REQUIRED");
        }
        QuestionType type = parseType(value(cells, columns, "question_type"));
        Set<String> correct = parseCorrect(value(cells, columns, "correct_answers"));

        List<OptionCommand> options = new ArrayList<>();
        for (String column : OPTION_COLUMNS) {
            String optionText = value(cells, columns, column);
            if (optionText != null) {
                String label = column.substring("option_".length()).toUpperCase(Locale.ROOT);
                options.add(new OptionCommand(label, optionText, correct.contains(label)));
            }
        }
        return new QuestionCommand(text, type, options,
                parseInt(value(cells, columns, "time_limit_secs")),
                parseMarks(value(cells, columns, "marks")));
    }

    private static QuestionType parseType(@Nullable String raw) {
        if (raw == null) {
            throw new BusinessRuleException("CSV_INVALID_QUESTION_TYPE", "question_type is required");
        }
        try {
            return QuestionType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            throw new BusinessRuleException("CSV_INVALID_QUESTION_TYPE", "Unknown question_type: " + raw);
        }
    }

    private static Set<String> parseCorrect(@Nullable String raw) {
        if (raw == null) {
            throw new BusinessRuleException("CSV_MISSING_CORRECT_ANSWER");
        }
        return Arrays.stream(raw.split("[|;,]"))
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private static @Nullable Integer parseInt(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return Integer.valueOf(raw);
        } catch (NumberFormatException ex) {
            throw new BusinessRuleException("CSV_INVALID_NUMBER", "time_limit_secs must be a whole number");
        }
    }

    private static @Nullable BigDecimal parseMarks(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            throw new BusinessRuleException("CSV_INVALID_NUMBER", "marks must be a number");
        }
    }

    private static @Nullable String value(List<String> cells, Map<String, Integer> columns, String name) {
        Integer index = columns.get(name);
        if (index == null || index >= cells.size()) {
            return null;
        }
        String raw = cells.get(index).trim();
        return raw.isEmpty() ? null : raw;
    }

    private static String describe(RuntimeException ex) {
        return ex instanceof BusinessRuleException rule ? rule.code() : "MALFORMED_ROW";
    }

    /** RFC-4180-style split for one line, shared with the other CSV importers. */
    static List<String> splitLine(String line) {
        return Csv.splitLine(line);
    }
}
