package et.tms.application.pipeline;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(2) // inside LoggingAspect, closest to the handler
public class ValidationAspect {
  private final Validator validator;

  public ValidationAspect(Validator validator) {
    this.validator = validator;
  }

  @Around(Pipeline.HANDLERS)
  public Object validate(ProceedingJoinPoint call) throws Throwable {
    Object request = call.getArgs()[0];
    Set<ConstraintViolation<Object>> violations = validator.validate(request);
    if (!violations.isEmpty()) {
      throw new ConstraintViolationException(violations);
    }
    return call.proceed();
  }
}
