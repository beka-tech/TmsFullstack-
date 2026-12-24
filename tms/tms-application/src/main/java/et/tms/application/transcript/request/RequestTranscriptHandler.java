package et.tms.application.transcript.request;

import et.tms.application.common.CapacityExceededException;
import et.tms.application.common.NotFoundException;
import et.tms.application.enrollment.port.EnrollmentRegistry;
import et.tms.application.pipeline.RequestHandler;
import et.tms.application.transcript.TranscriptRequest;
import et.tms.application.transcript.port.TranscriptQueue;
import et.tms.application.transcript.port.TranscriptStatusStore;
import et.tms.application.transcript.port.TranscriptStatusStore.Created;
import org.springframework.stereotype.Service;

@Service
public class RequestTranscriptHandler implements
    RequestHandler<RequestTranscriptCommand, Created> {
  private final EnrollmentRegistry students;
  private final TranscriptStatusStore store;
  private final TranscriptQueue queue;

  public RequestTranscriptHandler(EnrollmentRegistry students,
      TranscriptStatusStore store,
      TranscriptQueue queue) {
    this.students = students;
    this.store = store;
    this.queue = queue;
  }

  @Override
  public Created handle(RequestTranscriptCommand command) {
    long studentId = command.studentId();
    String idempotencyKey = command.idempotencyKey();

    // Check the student before creating a report to track.
    boolean studentExists = students.studentExists(studentId);
    if (!studentExists) {
      throw new NotFoundException(
          "Student not found",
          "No student with id %d.".formatted(studentId));
    }

    // A retry with the same key reuses the existing report and skips the queue.
    Created result = store.create(studentId, idempotencyKey);
    if (!result.isNew()) {
      return result;
    }

    // The worker needs the report ID to update the status as it processes the job.
    String reportId = result.status().reportId();
    TranscriptRequest job = new TranscriptRequest(studentId, reportId);
    boolean accepted = queue.offer(job);

    if (!accepted) {
      // No worker will receive this job. Remove the status and free the key for a retry.
      store.discard(reportId);
      throw new CapacityExceededException(
          "Transcript queue is full",
          "Try again in a few seconds.");
    }

    return result;
  }
}
