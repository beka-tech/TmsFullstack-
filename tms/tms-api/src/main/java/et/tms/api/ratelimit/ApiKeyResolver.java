package et.tms.api.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Decides who is calling. A known X-Api-Key gets its own bucket and
 * tier; everyone else shares the ANONYMOUS tier, one bucket per IP.
 */
@Component
public class ApiKeyResolver {
  public record Client(String partition, ApiKeyTier tier) {
  }

  private final String freeKey;
  private final String paidKey;

  public ApiKeyResolver(@Value("${TMS_FREE_API_KEY:}") String freeKey,
      @Value("${TMS_PAID_API_KEY:}") String paidKey) {
    if (!paidKey.isBlank() && paidKey.equals(freeKey)) {
      throw new IllegalArgumentException("Free and paid API keys must be different");
    }
    this.freeKey = freeKey;
    this.paidKey = paidKey;
  }

  public Client resolve(HttpServletRequest request) {
    String key = request.getHeader("X-Api-Key");
    if (!paidKey.isBlank() && paidKey.equals(key)) {
      return new Client("key:" + key, ApiKeyTier.PAID);
    }
    if (!freeKey.isBlank() && freeKey.equals(key)) {
      return new Client("key:" + key, ApiKeyTier.FREE);
    }
    // An unknown key is treated as no key. Otherwise a caller
    // could invent a fresh bucket with every request.
    return new Client("ip:" + request.getRemoteAddr(),
        ApiKeyTier.ANONYMOUS);
  }
}
