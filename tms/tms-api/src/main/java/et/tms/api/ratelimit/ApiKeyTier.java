package et.tms.api.ratelimit;

import java.time.Duration;

public enum ApiKeyTier {

  ANONYMOUS(10, 5),
  FREE(30, 10),
  PAID(200, 100);

  public static final Duration REFILL_PREIOD = Duration.ofSeconds(10);

  private final int capacity;
  private final int refillTokens;

  ApiKeyTier(int capacity, int refillTokens) {
    this.capacity = capacity;
    this.refillTokens = refillTokens;
  }

  public int capacity() {
    return capacity;
  }

  public int refillTokens() {
    return refillTokens;
  }
}
