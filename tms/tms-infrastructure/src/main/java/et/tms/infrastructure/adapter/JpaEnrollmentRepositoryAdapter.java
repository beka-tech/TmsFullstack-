package et.tms.infrastructure.adapter;

import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.domain.entity.Enrollment;
import et.tms.infrastructure.repository.EnrollmentRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaEnrollmentRepositoryAdapter implements et.tms.application.course.port.EnrollmentRepository {
    private final EnrollmentRepository enrollments;

    public JpaEnrollmentRepositoryAdapter(EnrollmentRepository enrollments) {
        this.enrollments = enrollments;
    }

    @Override
    public long countByCourseId(long courseId) {
        return enrollments.countByCourseId(courseId);
    }

    @Override
    public boolean existsByCourseIdAndStudentId(long courseId, long studentId) {
        return enrollments.existsByCourseIdAndStudentId(courseId, studentId);
    }

    @Override
    public Enrollment save(Enrollment enrollment) {
        return enrollments.saveAndFlush(enrollment);
    }

    @Override
    public Optional<EnrollmentResponse> findResponse(long courseId, long id) {
        return enrollments.findResponse(courseId, id);
    }

    @Override
    public List<EnrollmentResponse> findResponsesByCourse(long courseId) {
        return enrollments.findResponsesByCourse(courseId);
    }
}
