package et.tms.application.common;

/**
 * A business outcome, not an exception. The code is the contract:
 * clients branch on it, so it never changes once published.
 */
public record EnrollmentError(String code, String message) {
  public static EnrollmentError courseNotFound(String code) {
    return new EnrollmentError("course_not_found",
        "Course '%s' was not found.".formatted(code));
  }

  public static EnrollmentError studentNotFound(long studentId) {
    return new EnrollmentError("student_not_found",
        "Student %d was not found.".formatted(studentId));
  }

  public static EnrollmentError courseFull(String title, int capacity) {
    return new EnrollmentError("course_full",
        "Course '%s' is full (capacity %d)."
            .formatted(title, capacity));
  }

  public static EnrollmentError alreadyEnrolled(long studentId,
      String code) {
    return new EnrollmentError("already_enrolled",
        "Student %d is already enrolled in %s."
            .formatted(studentId, code));
  }
}