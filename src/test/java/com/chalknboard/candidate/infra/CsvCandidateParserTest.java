package com.chalknboard.candidate.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.candidate.application.AddCandidateCommand;
import com.chalknboard.shared.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;

class CsvCandidateParserTest {

    @Test
    void templateParsesIntoCandidates() {
        CsvCandidateParser.Parsed parsed = CsvCandidateParser.parse(CsvCandidateParser.TEMPLATE);

        assertThat(parsed.rowErrors()).isEmpty();
        assertThat(parsed.candidates()).hasSize(2);
        AddCandidateCommand first = parsed.candidates().get(0);
        assertThat(first.firstName()).isEqualTo("Asha");
        assertThat(first.lastName()).isEqualTo("Rao");
        assertThat(first.email()).isEqualTo("asha@example.com");
        assertThat(first.rollNumber()).isEqualTo("CS-01");
        assertThat(first.section()).isEqualTo("A");
    }

    @Test
    void columnsAreMatchedByHeaderSoOrderIsFree() {
        String csv = "email,last_name,first_name\nasha@example.com,Rao,Asha\n";

        AddCandidateCommand command = CsvCandidateParser.parse(csv).candidates().get(0);

        assertThat(command.firstName()).isEqualTo("Asha");
        assertThat(command.lastName()).isEqualTo("Rao");
        assertThat(command.email()).isEqualTo("asha@example.com");
    }

    @Test
    void quotedFieldsWithCommasArePreserved() {
        String csv = "first_name,last_name,email\n\"Asha, Jr\",Rao,asha@example.com\n";

        assertThat(CsvCandidateParser.parse(csv).candidates().get(0).firstName()).isEqualTo("Asha, Jr");
    }

    @Test
    void optionalColumnsMayBeAbsent() {
        String csv = "first_name,last_name,email\nAsha,Rao,asha@example.com\n";

        AddCandidateCommand command = CsvCandidateParser.parse(csv).candidates().get(0);

        assertThat(command.rollNumber()).isNull();
        assertThat(command.section()).isNull();
    }

    @Test
    void missingRequiredColumnIsRejected() {
        String csv = "first_name,email\nAsha,asha@example.com\n";

        assertThatThrownBy(() -> CsvCandidateParser.parse(csv))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CSV_PARSE_ERROR"));
    }

    @Test
    void missingFieldInARowIsReportedNotFatal() {
        String csv = "first_name,last_name,email\nAsha,,asha@example.com\nBilal,Khan,bilal@example.com\n";

        CsvCandidateParser.Parsed parsed = CsvCandidateParser.parse(csv);

        assertThat(parsed.candidates()).hasSize(1);
        assertThat(parsed.candidates().get(0).firstName()).isEqualTo("Bilal");
        assertThat(parsed.rowErrors()).containsExactly("Row 2: CSV_MISSING_FIELD");
    }

    @Test
    void emptyFileIsRejected() {
        assertThatThrownBy(() -> CsvCandidateParser.parse("  "))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CSV_PARSE_ERROR"));
    }

    @Test
    void headerOnlyFileIsRejected() {
        assertThatThrownBy(() -> CsvCandidateParser.parse("first_name,last_name,email\n"))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CSV_PARSE_ERROR"));
    }
}
