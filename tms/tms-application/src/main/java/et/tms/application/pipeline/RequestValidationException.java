package et.tms.application.pipeline;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

import java.util.Set;

/** Validation failure before an application handler executes. */
public class RequestValidationException extends ConstraintViolationException {
  public RequestValidationException(Set<? extends ConstraintViolation<?>> violations) {
    super(violations);
  }
}
