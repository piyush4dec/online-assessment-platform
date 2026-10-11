package com.chalknboard.result.domain;

/** Outbound port that renders a report to CSV. Implemented in infra (a real S3/PDF stack in prod). */
public interface ReportFormatter {

    String rankListCsv(RankListReport report);

    String questionAnalysisCsv(QuestionAnalysisReport report);
}
