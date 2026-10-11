package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.result.domain.QuestionAnalysisReport;
import com.chalknboard.result.domain.QuestionAnalysisReport.QuestionAnalysisRow;
import com.chalknboard.result.domain.RankListReport;
import com.chalknboard.result.domain.RankListReport.RankListRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CsvReportAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();

    private final CsvReportAdapter adapter = new CsvReportAdapter();

    @Test
    void rankListCsvHasAHeaderAndOneRowPerCandidate() {
        RankListReport report = new RankListReport(EXAM, "Midterm", List.of(
                new RankListRow(1, "Asha Rao", "R-1", new BigDecimal("9.00"), new BigDecimal("10.00"),
                        new BigDecimal("90.00"), new BigDecimal("100.00")),
                new RankListRow(2, "Bilal, Khan", "R-2", new BigDecimal("5.00"), new BigDecimal("10.00"),
                        new BigDecimal("50.00"), new BigDecimal("0.00"))));

        String csv = adapter.rankListCsv(report);

        assertThat(csv).startsWith("rank,candidateName,rollNumber,totalScore,maxPossibleScore,percentage,percentile\n");
        assertThat(csv).contains("1,Asha Rao,R-1,9.00,10.00,90.00,100.00");
        // A name containing a comma is quoted per RFC 4180.
        assertThat(csv).contains("\"Bilal, Khan\",R-2,5.00,10.00,50.00,0.00");
    }

    @Test
    void questionAnalysisCsvHasAHeaderAndOneRowPerQuestion() {
        UUID question = UUID.randomUUID();
        QuestionAnalysisReport report = new QuestionAnalysisReport(EXAM, "Midterm", List.of(
                new QuestionAnalysisRow(question, 7, 2, 1, new BigDecimal("77.78"))));

        String csv = adapter.questionAnalysisCsv(report);

        assertThat(csv).startsWith("questionId,correctCount,incorrectCount,unansweredCount,accuracy\n");
        assertThat(csv).contains(question + ",7,2,1,77.78");
    }

    @Test
    void anEmptyReportStillCarriesItsHeader() {
        assertThat(adapter.rankListCsv(new RankListReport(EXAM, "Midterm", List.of())))
                .isEqualTo("rank,candidateName,rollNumber,totalScore,maxPossibleScore,percentage,percentile\n");
    }
}
