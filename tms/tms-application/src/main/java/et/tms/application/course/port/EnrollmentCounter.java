package et.tms.application.course.port;

public interface EnrollmentCounter {
    long countByCourseId(long courseId);
}
