package et.tms.application.transcript.request;

import jakarta.validation.constraints.Positive;

public record RequestTranscriptCommand(
    @Positive(message = "Student ID must be a positive number.") long studentId,
    String idempotencyKey) {
}
