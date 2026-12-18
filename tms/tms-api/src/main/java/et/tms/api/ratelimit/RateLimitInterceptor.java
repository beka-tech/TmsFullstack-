package et.tms.api.ratelimit;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {
  private final ApiKeyResolver resolver;
  private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

  public RateLimitInterceptor(ApiKeyResolver resolver) {
    this.resolver = resolver;
  }

  @Override
  public boolean preHandle(HttpServletRequest request,
      HttpServletResponse response, Object handler) {
    ApiKeyResolver.Client client = resolver.resolve(request);
    Bucket bucket = buckets.computeIfAbsent(client.partition(),
        partition -> newBucket(client.tier()));
    ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
    if (probe.isConsumed()) {
      return true;
    }
    long seconds = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(
        probe.getNanosToWaitForRefill()
            + TimeUnit.SECONDS.toNanos(1) - 1));
    throw new RateLimitExceededException(
        "%s tier allows %d requests per burst. Try again in %ds."
            .formatted(client.tier(),
                client.tier().capacity(), seconds),
        seconds);
  }

  static Bucket newBucket(ApiKeyTier tier) {
    return Bucket.builder()
        .addLimit(limit -> limit.capacity(tier.capacity())
            .refillIntervally(tier.refillTokens(),
                ApiKeyTier.REFILL_PERIOD))
        .build();
  }
}