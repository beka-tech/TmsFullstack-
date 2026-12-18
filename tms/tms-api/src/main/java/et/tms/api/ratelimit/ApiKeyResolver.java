package et.tms.api.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Decides who is calling. A known X-Api-Key gets its own bucket and
 * tier; everyone else shares the ANONYMOUS tier, one bucket per IP.
 */
@Component
public class ApiKeyResolver {
  public record Client(String partition, ApiKeyTier tier) {
  }

  // Demo keys. In production they come from a store, never a literal.
  private static final Map<String, ApiKeyTier> KEYS = Map.of(
      "tms-free-demo-001", ApiKeyTier.FREE,
      "tms-paid-001", ApiKeyTier.PAID);

  public Client resolve(HttpServletRequest request) {
    String key = request.getHeader("X-Api-Key");
    ApiKeyTier tier = (key == null) ? null : KEYS.get(key);
    if (tier != null) {
      return new Client("key:" + key, tier);
    }
    // An unknown key is treated as no key. Otherwise a caller
    // could invent a fresh bucket with every request.
    return new Client("ip:" + request.getRemoteAddr(),
        ApiKeyTier.ANONYMOUS);
  }
}