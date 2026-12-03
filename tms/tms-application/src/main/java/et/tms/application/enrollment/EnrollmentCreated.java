package et.tms.application.enrollment;

public record EnrollmentCreated(long enrollmentId, long studentId,
    String courseCode) {
}
