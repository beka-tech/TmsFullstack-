package et.tms.infrastructure.caching;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** The business signal: is the course cache doing its job? */
@Component
public class CacheMetrics {
  private final Counter hits;
  private final Counter misses;

  public CacheMetrics(MeterRegistry registry) {
    this.hits = Counter.builder("tms.cache.hits")
        .description("Course cache hits")
        .tag("key.kind", "course")
        .register(registry);
    this.misses = Counter.builder("tms.cache.misses")
        .description("Course cache misses")
        .tag("key.kind", "course")
        .register(registry);
  }

  public void hit() {
    hits.increment();
  }

  public void miss() {
    misses.increment();
  }
}