package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.application.AddCandidateCommand;
import com.chalknboard.candidate.application.CandidateResponse;
import com.chalknboard.candidate.application.CsvUploadResult;
import com.chalknboard.candidate.application.ListCandidatesUseCase;
import com.chalknboard.candidate.application.RegisterCandidateUseCase;
import com.chalknboard.candidate.application.RemoveCandidateUseCase;
import com.chalknboard.candidate.application.UploadCandidatesUseCase;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/exams/{examId}/candidates")
@RequiresRole(UserRole.INSTITUTION_ADMIN)
class CandidateController {

    record CandidateRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotBlank @Email String email,
            String rollNumber,
            String section) {

        AddCandidateCommand toCommand() {
            return new AddCandidateCommand(firstName, lastName, email, rollNumber, section);
        }
    }

    private final ListCandidatesUseCase list;
    private final RegisterCandidateUseCase register;
    private final RemoveCandidateUseCase remove;
    private final UploadCandidatesUseCase upload;

    CandidateController(ListCandidatesUseCase list, RegisterCandidateUseCase register,
                        RemoveCandidateUseCase remove, UploadCandidatesUseCase upload) {
        this.list = list;
        this.register = register;
        this.remove = remove;
        this.upload = upload;
    }

    @GetMapping
    List<CandidateResponse> list(@PathVariable UUID examId) {
        return list.list(examId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CandidateResponse register(@PathVariable UUID examId, @Valid @RequestBody CandidateRequest body) {
        return register.register(examId, body.toCommand());
    }

    @DeleteMapping("/{candidateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID examId, @PathVariable UUID candidateId) {
        remove.remove(examId, candidateId);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    CsvUploadResult upload(@PathVariable UUID examId, @RequestPart("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new BusinessRuleException("CSV_PARSE_ERROR", "The file is empty");
        }
        CsvCandidateParser.Parsed parsed = CsvCandidateParser.parse(
                new String(file.getBytes(), StandardCharsets.UTF_8));
        if (!parsed.rowErrors().isEmpty()) {
            return CsvUploadResult.of(0, 0, parsed.rowErrors());
        }
        return upload.upload(examId, parsed.candidates());
    }

    @GetMapping("/template")
    ResponseEntity<String> template(@PathVariable UUID examId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"candidate-template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(CsvCandidateParser.TEMPLATE);
    }
}
