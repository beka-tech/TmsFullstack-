package et.tms.application.transcript.port;

import et.tms.application.transcript.TranscriptStatus;
import java.util.Optional;

public interface TranscriptStatusStore {
  /** What create() did: made a new status, or found the earlier one. */
  record Created(TranscriptStatus status, boolean isNew) {
  }

  /**
   * Creates a Queued status. With an idempotency key, the same key
   * always returns the first status instead of creating another.
   */
  Created create(long studentId, String idempotencyKey);

  void markProcessing(String reportId);

  void markReady(String reportId, String downloadUrl);

  void markFailed(String reportId, String error);

  /** Compensation: forget a status that was never queued. */
  void discard(String reportId);

  Optional<TranscriptStatus> find(String reportId);
}
