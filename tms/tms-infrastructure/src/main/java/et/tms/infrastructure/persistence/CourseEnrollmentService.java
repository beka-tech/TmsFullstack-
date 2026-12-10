package et.tms.infrastructure.persistence;

import et.tms.application.common.NotFoundException;
import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.application.course.port.CourseRepository;
import et.tms.application.course.port.EnrollmentRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M6's read side. The write moved to EnrollStudentHandler. */
@Service
public class CourseEnrollmentService {
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;

    public CourseEnrollmentService(CourseRepository courses,
                                   EnrollmentRepository enrollments) {
        this.courses = courses;
        this.enrollments = enrollments;
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse get(long courseId, long id) {
        return enrollments.findResponse(courseId, id).orElseThrow(() ->
                new NotFoundException("Enrollment not found",
                        "Course %d has no enrollment %d.".formatted(courseId, id)));
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> listByCourse(long courseId) {
        if (!courses.existsById(courseId)) {
            throw new NotFoundException("Course not found",
                    "No course with id %d.".formatted(courseId));
        }

        return enrollments.findResponsesByCourse(courseId);
    }
}
