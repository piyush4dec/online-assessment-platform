package com.chalknboard.candidate.application;

import java.util.List;
import java.util.UUID;

public interface UploadCandidatesUseCase {

    CsvUploadResult upload(UUID examId, List<AddCandidateCommand> commands);
}
