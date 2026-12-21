package et.tms.infrastructure.transcripts;

import et.tms.application.transcript.port.TranscriptStatusStore;
import et.tms.application.transcript.TranscriptState;
import et.tms.application.transcript.TranscriptStatus;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Component;

@Component
public class InMemoryTranscriptStatusStore
    implements TranscriptStatusStore {
  private final ConcurrentMap<String, TranscriptStatus> byReportId = new ConcurrentHashMap<>();
  private final ConcurrentMap<String, String> byKey = new ConcurrentHashMap<>();
  private final Clock clock = Clock.systemUTC();

  @Override
  public Created create(long studentId, String idempotencyKey) {
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      return new Created(queued(studentId), true);
    }
    AtomicBoolean isNew = new AtomicBoolean();
    // computeIfAbsent is atomic: two racing POSTs with one key
    // still produce exactly one status.
    String reportId = byKey.computeIfAbsent(idempotencyKey, key -> {
      isNew.set(true);
      return queued(studentId).reportId();
    });
    return new Created(byReportId.get(reportId), isNew.get());
  }

  @Override
  public void markProcessing(String reportId) {
    transition(reportId, TranscriptState.QUEUED,
        s -> s.processing(clock.instant()));
  }

  @Override
  public void markReady(String reportId, String downloadUrl) {
    transition(reportId, TranscriptState.PROCESSING,
        s -> s.ready(clock.instant(), downloadUrl));
  }

  @Override
  public void markFailed(String reportId, String error) {
    transition(reportId, TranscriptState.PROCESSING,
        s -> s.failed(clock.instant(), error));
  }

  @Override
  public void discard(String reportId) {
    byReportId.remove(reportId);
    byKey.values().remove(reportId);
  }

  @Override
  public Optional<TranscriptStatus> find(String reportId) {
    return Optional.ofNullable(byReportId.get(reportId));
  }

  private TranscriptStatus queued(long studentId) {
    String reportId = UUID.randomUUID().toString()
        .replace("-", "").substring(0, 12);
    TranscriptStatus status = TranscriptStatus.queued(
        reportId, studentId, clock.instant());
    byReportId.put(reportId, status);
    return status;
  }

  private void transition(String reportId, TranscriptState allowedFrom,
      UnaryOperator<TranscriptStatus> change) {
    byReportId.compute(reportId, (id, current) -> {
      if (current == null) {
        throw new IllegalStateException(
            "Unknown report id %s.".formatted(reportId));
      }
      if (current.state() != allowedFrom) {
        throw new IllegalStateException(
            ("Cannot move %s from %s via this transition "
                + "(expected %s).").formatted(reportId,
                    current.state(), allowedFrom));
      }
      return change.apply(current);
    });
  }
}