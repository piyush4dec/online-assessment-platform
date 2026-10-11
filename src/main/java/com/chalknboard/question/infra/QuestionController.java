package com.chalknboard.question.infra;

import com.chalknboard.question.application.AddQuestionUseCase;
import com.chalknboard.question.application.CsvImportResult;
import com.chalknboard.question.application.ImportQuestionsUseCase;
import com.chalknboard.question.application.ListQuestionsUseCase;
import com.chalknboard.question.application.OptionCommand;
import com.chalknboard.question.application.QuestionCommand;
import com.chalknboard.question.application.QuestionResponse;
import com.chalknboard.question.application.RemoveQuestionUseCase;
import com.chalknboard.question.application.UpdateQuestionUseCase;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.QuestionType;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/exams/{examId}/questions")
@RequiresRole(UserRole.INSTITUTION_ADMIN)
class QuestionController {

    record OptionRequest(@NotBlank String label, @NotBlank String text, boolean correct) {
    }

    record QuestionRequest(
            @NotBlank String text,
            @NotNull QuestionType type,
            @NotNull @Size(min = 2, max = 6) List<@Valid OptionRequest> options,
            Integer timeLimitSecs,
            BigDecimal marksOverride) {

        QuestionCommand toCommand() {
            return new QuestionCommand(text, type,
                    options.stream().map(o -> new OptionCommand(o.label(), o.text(), o.correct())).toList(),
                    timeLimitSecs, marksOverride);
        }
    }

    private final ListQuestionsUseCase list;
    private final AddQuestionUseCase add;
    private final UpdateQuestionUseCase update;
    private final RemoveQuestionUseCase remove;
    private final ImportQuestionsUseCase importQuestions;

    QuestionController(ListQuestionsUseCase list, AddQuestionUseCase add, UpdateQuestionUseCase update,
                       RemoveQuestionUseCase remove, ImportQuestionsUseCase importQuestions) {
        this.list = list;
        this.add = add;
        this.update = update;
        this.remove = remove;
        this.importQuestions = importQuestions;
    }

    @GetMapping
    List<QuestionResponse> list(@PathVariable UUID examId) {
        return list.list(examId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    QuestionResponse add(@PathVariable UUID examId, @Valid @RequestBody QuestionRequest body) {
        return add.add(examId, body.toCommand());
    }

    @PutMapping("/{questionId}")
    QuestionResponse update(@PathVariable UUID examId, @PathVariable UUID questionId,
                            @Valid @RequestBody QuestionRequest body) {
        return update.update(examId, questionId, body.toCommand());
    }

    @DeleteMapping("/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID examId, @PathVariable UUID questionId) {
        remove.remove(examId, questionId);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    CsvImportResult importCsv(@PathVariable UUID examId, @RequestPart("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new BusinessRuleException("CSV_PARSE_ERROR", "The file is empty");
        }
        CsvQuestionParser.Parsed parsed = CsvQuestionParser.parse(new String(file.getBytes(), StandardCharsets.UTF_8));
        if (!parsed.rowErrors().isEmpty()) {
            return CsvImportResult.rejected(parsed.rowErrors());
        }
        return importQuestions.importAll(examId, parsed.questions());
    }

    @GetMapping("/template")
    ResponseEntity<String> template(@PathVariable UUID examId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"question-template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(CsvQuestionParser.TEMPLATE);
    }
}
