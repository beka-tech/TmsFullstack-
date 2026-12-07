package et.tms.application.enrollment.enroll;

public record EnrollmentCreated(long enrollmentId, long studentId,
    String courseCode) {
}
