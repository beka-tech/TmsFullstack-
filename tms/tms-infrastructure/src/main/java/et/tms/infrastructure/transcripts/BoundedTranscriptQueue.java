package et.tms.infrastructure.transcripts;

import et.tms.application.transcript.port.TranscriptQueue;
import et.tms.application.transcript.TranscriptRequest;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import org.springframework.stereotype.Component;

/** A bounded in-memory queue: the worker's in-tray. */
@Component
public class BoundedTranscriptQueue implements TranscriptQueue {
  public static final int CAPACITY = 100;
  private final BlockingQueue<TranscriptRequest> queue = new ArrayBlockingQueue<>(CAPACITY);

  @Override
  public boolean offer(TranscriptRequest request) {
    return queue.offer(request); // never blocks a request
  }

  /** Called by the worker; waits until there is something to do. */
  public TranscriptRequest take() throws InterruptedException {
    return queue.take();
  }

  public int size() {
    return queue.size();
  }
}