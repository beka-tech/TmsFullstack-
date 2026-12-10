package et.tms.infrastructure.service;

import et.tms.application.report.CourseAverageGpa;
import et.tms.application.report.CourseEnrollmentCount;
import et.tms.application.report.RegistrarQueries;
import et.tms.application.report.StudentSummary;
import et.tms.infrastructure.repository.CourseRepository;
import et.tms.infrastructure.repository.EnrollmentRepository;
import et.tms.infrastructure.repository.StudentRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class JpaRegistrarQueries implements RegistrarQueries {
    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;

    public JpaRegistrarQueries(StudentRepository students, CourseRepository courses,
                               EnrollmentRepository enrollments) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
    }

    @Override
    public long activeStudentCount(BigDecimal minimumGpa) {
        return students.countByActiveTrueAndGpaGreaterThanEqual(minimumGpa);
    }

    @Override
    public List<CourseEnrollmentCount> enrollmentCounts() {
        return courses.coursesByEnrollmentCount();
    }

    @Override
    public List<CourseAverageGpa> averageGpa() {
        return enrollments.averageGpaPerCourse();
    }

    @Override
    public List<String> withoutEnrollmentsSubquery() {
        return students.namesWithoutEnrollmentsSubquery();
    }

    @Override
    public List<String> withoutEnrollmentsLeftJoin() {
        return students.namesWithoutEnrollmentsLeftJoin();
    }

    @Override
    public Slice<StudentSummary> getStudents(int page) {
        var pageable = PageRequest.of(page - 1, 20, Sort.by("name", "id"));
        return students.findSummaries(pageable);
    }
}
