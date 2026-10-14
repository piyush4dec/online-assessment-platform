package com.chalknboard.result.infra;

import com.chalknboard.result.domain.QuestionAnalysisReport;
import com.chalknboard.result.domain.RankListReport;
import com.chalknboard.result.domain.ReportFormatter;
import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Renders reports as RFC-4180 CSV. */
class CsvReportAdapter implements ReportFormatter {

    private static final String LINE = "\n";

    @Override
    public String rankListCsv(RankListReport report) {
        StringBuilder csv = new StringBuilder();
        csv.append(line("rank", "candidateName", "rollNumber", "totalScore",
                "maxPossibleScore", "percentage", "percentile"));
        for (RankListReport.RankListRow row : report.rows()) {
            csv.append(line(
                    String.valueOf(row.rank()),
                    row.candidateName(),
                    Objects.toString(row.rollNumber(), ""),
                    decimal(row.totalScore()),
                    decimal(row.maxPossibleScore()),
                    decimal(row.percentage()),
                    decimal(row.percentile())));
        }
        return csv.toString();
    }

    @Override
    public String questionAnalysisCsv(QuestionAnalysisReport report) {
        StringBuilder csv = new StringBuilder();
        csv.append(line("questionId", "correctCount", "incorrectCount", "unansweredCount", "accuracy"));
        for (QuestionAnalysisReport.QuestionAnalysisRow row : report.rows()) {
            csv.append(line(
                    String.valueOf(row.questionId()),
                    String.valueOf(row.correctCount()),
                    String.valueOf(row.incorrectCount()),
                    String.valueOf(row.unansweredCount()),
                    decimal(row.accuracy())));
        }
        return csv.toString();
    }

    private static String line(String... cells) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(cells[i]));
        }
        return line.append(LINE).toString();
    }

    private static String decimal(@Nullable BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private static String escape(String value) {
        String safe = value == null ? "" : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return '"' + safe.replace("\"", "\"\"") + '"';
        }
        return safe;
    }
}
