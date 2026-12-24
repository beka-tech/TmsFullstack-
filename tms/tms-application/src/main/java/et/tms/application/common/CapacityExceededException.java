package et.tms.application.common;

/** We are healthy but full. The API answers 503 with Retry-After. */
public class CapacityExceededException extends ApplicationException {
  public CapacityExceededException(String title, String detail) {
    super(title, detail);
  }
}
