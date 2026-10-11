package com.chalknboard.question.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.question.application.QuestionCommand;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CsvQuestionParserTest {

    private static final String HEADER = "question_text,question_type,option_a,option_b,option_c,option_d,"
            + "option_e,option_f,correct_answers,time_limit_secs,marks\n";

    @Test
    void templateParsesCleanly() {
        CsvQuestionParser.Parsed parsed = CsvQuestionParser.parse(CsvQuestionParser.TEMPLATE);

        assertThat(parsed.rowErrors()).isEmpty();
        assertThat(parsed.questions()).hasSize(3);
    }

    @Test
    void parsesEachColumnIntoTheCommand() {
        String csv = HEADER + "\"What is 2+2?\",MCQ_SINGLE,3,4,5,,,,B,60,1.5\n";

        QuestionCommand command = CsvQuestionParser.parse(csv).questions().get(0);

        assertThat(command.text()).isEqualTo("What is 2+2?");
        assertThat(command.type()).isEqualTo(QuestionType.MCQ_SINGLE);
        assertThat(command.options()).hasSize(3);
        assertThat(command.options().get(1).label()).isEqualTo("B");
        assertThat(command.options().get(1).correct()).isTrue();
        assertThat(command.options().get(0).correct()).isFalse();
        assertThat(command.timeLimitSecs()).isEqualTo(60);
        assertThat(command.marksOverride()).isEqualByComparingTo(new BigDecimal("1.5"));
    }

    @Test
    void multipleCorrectAnswersCanBeSeparatedByPipeSemicolonOrComma() {
        String csv = HEADER + "Pick,MCQ_MULTI,a,b,c,d,,,A|C,,\n"
                + "Pick2,MCQ_MULTI,a,b,c,d,,,B;D,,\n"
                + "Pick3,MCQ_MULTI,a,b,c,d,,,\"A, C\",,\n";

        var questions = CsvQuestionParser.parse(csv).questions();

        assertThat(questions.get(0).options().stream().filter(o -> o.correct()).map(o -> o.label()))
                .containsExactlyInAnyOrder("A", "C");
        assertThat(questions.get(1).options().stream().filter(o -> o.correct()).map(o -> o.label()))
                .containsExactlyInAnyOrder("B", "D");
        assertThat(questions.get(2).options().stream().filter(o -> o.correct()).map(o -> o.label()))
                .containsExactlyInAnyOrder("A", "C");
    }

    @Test
    void quotedFieldsKeepCommasAndEscapedQuotes() {
        String csv = HEADER + "\"Is it \"\"ok\"\", really?\",TRUE_FALSE,True,False,,,,,A,,\n";

        assertThat(CsvQuestionParser.parse(csv).questions().get(0).text()).isEqualTo("Is it \"ok\", really?");
    }

    @Test
    void columnOrderIsIrrelevant() {
        String csv = "correct_answers,option_b,option_a,question_type,question_text\n"
                + "A,two,one,MCQ_SINGLE,Reordered\n";

        QuestionCommand command = CsvQuestionParser.parse(csv).questions().get(0);

        assertThat(command.text()).isEqualTo("Reordered");
        assertThat(command.options()).extracting(o -> o.label()).containsExactly("A", "B");
    }

    @Test
    void rowErrorsAreCollectedWithLineNumbers() {
        String csv = HEADER
                + "Good,MCQ_SINGLE,a,b,,,,,A,,\n"
                + "Bad type,WHATEVER,a,b,,,,,A,,\n"
                + "Bad marks,MCQ_SINGLE,a,b,,,,,A,,oops\n"
                + ",MCQ_SINGLE,a,b,,,,,A,,\n";

        CsvQuestionParser.Parsed parsed = CsvQuestionParser.parse(csv);

        assertThat(parsed.questions()).hasSize(1);
        assertThat(parsed.rowErrors()).containsExactly(
                "Line 3: CSV_INVALID_QUESTION_TYPE",
                "Line 4: CSV_INVALID_NUMBER",
                "Line 5: QUESTION_TEXT_REQUIRED");
    }

    @Test
    void missingCorrectAnswerIsARowError() {
        String csv = HEADER + "Q,MCQ_SINGLE,a,b,,,,,,,\n";

        assertThat(CsvQuestionParser.parse(csv).rowErrors())
                .containsExactly("Line 2: CSV_MISSING_CORRECT_ANSWER");
    }

    @Test
    void nonNumericTimeLimitIsARowError() {
        String csv = HEADER + "Q,MCQ_SINGLE,a,b,,,,,A,soon,\n";

        assertThat(CsvQuestionParser.parse(csv).rowErrors()).containsExactly("Line 2: CSV_INVALID_NUMBER");
    }

    @Test
    void missingRequiredColumnFailsWholeFile() {
        assertThatThrownBy(() -> CsvQuestionParser.parse("question_text,question_type,option_a\nQ,MCQ_SINGLE,a\n"))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CSV_PARSE_ERROR"));
    }

    @Test
    void emptyFileFailsWholeFile() {
        assertThatThrownBy(() -> CsvQuestionParser.parse("   "))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void headerOnlyFileHasNoQuestions() {
        assertThatThrownBy(() -> CsvQuestionParser.parse(HEADER))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CSV_PARSE_ERROR"));
    }

    @Test
    void splitLineHandlesEmptyTrailingCells() {
        assertThat(CsvQuestionParser.splitLine("a,,c,")).containsExactly("a", "", "c", "");
    }
}
