export const CANDIDATE_CSV_TEMPLATE = [
  "first_name,last_name,email,roll_number,section",
  "Asha,Rao,asha@example.com,CS-01,A",
  "Bilal,Khan,bilal@example.com,CS-02,B",
  "",
].join("\n");

export const QUESTION_CSV_TEMPLATE = [
  "question_text,question_type,option_a,option_b,option_c,option_d,option_e,option_f,correct_answers,time_limit_secs,marks",
  '"What is 2 + 2?",MCQ_SINGLE,3,4,5,6,,,B,60,1',
  '"Pick the primes",MCQ_MULTI,2,4,5,9,,,A|C,,',
  '"The sky is blue",TRUE_FALSE,True,False,,,,,A,,',
  "",
].join("\n");

export function downloadText(filename: string, content: string): void {
  const blob = new Blob([content], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  URL.revokeObjectURL(url);
}
