package et.tms.api.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Holds a permit for the whole request: preHandle to afterCompletion. */
@Component
public class ConcurrencyInterceptor implements HandlerInterceptor {
  private static final String HELD = ConcurrencyInterceptor.class.getName() + ".held";
  private final ConcurrencyGate gate;

  public ConcurrencyInterceptor(ConcurrencyGate gate) {
    this.gate = gate;
  }

  @Override
  public boolean preHandle(HttpServletRequest request,
      HttpServletResponse response, Object handler)
      throws InterruptedException {
    if (!"POST".equals(request.getMethod())) {
      return true;
    }
    if (!gate.acquire()) {
      throw new RateLimitExceededException(
          "Too many transcript requests are waiting. "
              + "Try again shortly.",
          5);
    }
    request.setAttribute(HELD, Boolean.TRUE);
    return true;
  }

  @Override
  public void afterCompletion(HttpServletRequest request,
      HttpServletResponse response,
      Object handler, Exception ex) {
    if (request.getAttribute(HELD) != null) {
      gate.release();
    }
  }
}