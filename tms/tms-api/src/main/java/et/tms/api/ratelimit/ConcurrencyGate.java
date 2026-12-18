package et.tms.api.ratelimit;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * At most N requests run at once, up to M more wait in line (oldest
 * first), anyone beyond that is turned away.
 */
@Component
public class ConcurrencyGate {
  private final Semaphore running;
  private final AtomicInteger waiting = new AtomicInteger();
  private final int queueLimit;

  public ConcurrencyGate(
      @Value("${tms.limits.transcripts.concurrent:5}") int permits,
      @Value("${tms.limits.transcripts.queue:20}") int queueLimit) {
    this.running = new Semaphore(permits, true); // fair = FIFO
    this.queueLimit = queueLimit;
  }

  /** @return false when the line is already full. */
  public boolean acquire() throws InterruptedException {
    // The timed overload honours fairness; plain tryAcquire() does not.
    if (running.tryAcquire(0, TimeUnit.SECONDS)) {
      return true;
    }
    if (waiting.incrementAndGet() > queueLimit) {
      waiting.decrementAndGet();
      return false;
    }
    try {
      running.acquire();
      return true;
    } finally {
      waiting.decrementAndGet();
    }
  }

  public void release() {
    running.release();
  }

  public int waiting() {
    return waiting.get();
  }
}