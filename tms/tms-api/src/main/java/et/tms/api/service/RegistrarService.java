package et.tms.api.service;

import et.tms.application.report.CourseEnrollmentCount;
import et.tms.infrastructure.persistence.CourseRepository;
import et.tms.infrastructure.persistence.EnrollmentRepository;
import et.tms.infrastructure.persistence.StudentRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RegistrarService {
    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;


    public RegistrarService(StudentRepository students, CourseRepository courses, EnrollmentRepository enrollments) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
    }
    @Transactional
    public List<CourseEnrollmentCount> getTopCourses() {

        Pageable topFive = PageRequest.of(0, 5);

        return courses.coursesByEnrollmentCount(
        );
    }
}
