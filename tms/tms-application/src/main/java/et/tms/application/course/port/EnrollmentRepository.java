package et.tms.application.course.port;

import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.domain.entity.Enrollment;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends EnrollmentCounter {
    boolean existsByCourseIdAndStudentId(long courseId, long studentId);

    Enrollment save(Enrollment enrollment);

    Optional<EnrollmentResponse> findResponse(long courseId, long id);

    List<EnrollmentResponse> findResponsesByCourse(long courseId);
}
