package et.tms.application.pipeline;

import java.util.UUID;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(1) // lowest number = outermost: wraps ValidationAspect
public class LoggingAspect {
  private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);

  @Around(Pipeline.HANDLERS)
  public Object around(ProceedingJoinPoint call) throws Throwable {
    String request = call.getArgs()[0].getClass().getSimpleName();
    String existingCorrelationId = MDC.get("correlationId");
    String cid = existingCorrelationId != null ? existingCorrelationId : correlationId();
    long started = System.nanoTime();
    MDC.put("requestName", request); // the "log scope"
    if (existingCorrelationId == null) {
      MDC.put("correlationId", cid);
    }
    try {
      log.info("Handling {} (cid={})", request, cid);
      Object response = call.proceed();
      log.info("Handled {} in {}ms (cid={})",
          request, millisSince(started), cid);
      return response;
    } catch (Throwable ex) {
      log.warn("Failed {} after {}ms (cid={}): {}", request,
          millisSince(started), cid, ex.getClass().getName());
      throw ex;
    } finally {
      MDC.remove("requestName");
      if (existingCorrelationId == null) {
        MDC.remove("correlationId");
      }
    }
  }

  // Micrometer Tracing (Exercise 9) puts the trace id in the MDC.
  private static String correlationId() {
    String traceId = MDC.get("traceId");
    return traceId != null ? traceId
        : UUID.randomUUID().toString().replace("-", "")
            .substring(0, 16);
  }

  private static long millisSince(long startedNanos) {
    return (System.nanoTime() - startedNanos) / 1_000_000;
  }
}