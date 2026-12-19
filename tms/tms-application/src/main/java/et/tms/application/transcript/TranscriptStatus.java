package et.tms.application.transcript;

import java.time.Instant;

public record TranscriptStatus(
    String reportId,
    long studentId,
    TranscriptState state,
    Instant requestedAt,
    Instant startedAt,
    Instant completedAt,
    String downloadUrl,
    String errorMessage) {
  public static TranscriptStatus queued(String reportId, long studentId,
      Instant now) {
    return new TranscriptStatus(reportId, studentId,
        TranscriptState.QUEUED, now, null, null, null, null);
  }

  public TranscriptStatus processing(Instant now) {
    return new TranscriptStatus(reportId, studentId,
        TranscriptState.PROCESSING, requestedAt, now,
        null, null, null);
  }

  public TranscriptStatus ready(Instant now, String url) {
    return new TranscriptStatus(reportId, studentId,
        TranscriptState.READY, requestedAt, startedAt,
        now, url, null);
  }

  public TranscriptStatus failed(Instant now, String error) {
    return new TranscriptStatus(reportId, studentId,
        TranscriptState.FAILED, requestedAt, startedAt,
        now, null, error);
  }
}