package et.tms.application.transcript;

/** What travels through the queue to the worker. */
public record TranscriptRequest(long studentId, String reportId) {
}
