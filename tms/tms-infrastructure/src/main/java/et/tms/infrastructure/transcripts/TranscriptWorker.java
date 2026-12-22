package et.tms.infrastructure.transcripts;

import et.tms.application.transcript.port.TranscriptStatusStore;
import et.tms.application.transcript.TranscriptRequest;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/** Starts and stops with the application; one virtual thread. */
@Component
public class TranscriptWorker implements SmartLifecycle {
  private static final Logger log = LoggerFactory.getLogger(TranscriptWorker.class);
  private final BoundedTranscriptQueue queue;
  private final TranscriptStatusStore store;
  private final Duration workDuration;
  private volatile Thread thread;

  public TranscriptWorker(BoundedTranscriptQueue queue,
      TranscriptStatusStore store,
      @Value("${tms.transcripts.work-duration:5s}") Duration workDuration) {
    this.queue = queue;
    this.store = store;
    this.workDuration = workDuration;
  }

  @Override
  public void start() {
    thread = Thread.ofVirtual().name("transcript-worker")
        .start(this::run);
  }

  @Override
  public void stop() {
    Thread worker = thread;
    thread = null;
    if (worker != null) {
      worker.interrupt(); // the "cancellation token"
      try {
        worker.join(Duration.ofSeconds(5));
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }

  @Override
  public boolean isRunning() {
    return thread != null;
  }

  private void run() {
    log.info("Transcript worker started.");
    try {
      while (true) {
        process(queue.take());
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    log.info("Transcript worker stopped.");
  }

  private void process(TranscriptRequest request)
      throws InterruptedException {
    String reportId = request.reportId();
    try {
      store.markProcessing(reportId);
      log.info("Generating transcript {} for student {}",
          reportId, request.studentId());
      Thread.sleep(workDuration); // read data, render PDF, save
      String url = "/api/v2/transcripts/%s/download"
          .formatted(reportId);
      store.markReady(reportId, url);
      log.info("Transcript ready: {}", reportId);
    } catch (InterruptedException e) {
      log.warn("Shutdown: transcript {} did not complete", reportId);
      throw e;
    } catch (RuntimeException e) {
      log.error("Failed to generate transcript {}", reportId, e);
      fail(reportId, e.getMessage());
    }
  }

  private void fail(String reportId, String message) {
    try {
      store.markFailed(reportId, message);
    } catch (IllegalStateException e) {
      log.warn("Could not record failure for {}: {}",
          reportId, e.getMessage());
    }
  }
}