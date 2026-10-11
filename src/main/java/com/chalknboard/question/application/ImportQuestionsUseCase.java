package com.chalknboard.question.application;

import java.util.UUID;
import java.util.List;

public interface ImportQuestionsUseCase {

    CsvImportResult importAll(UUID examId, List<QuestionCommand> commands);
}
