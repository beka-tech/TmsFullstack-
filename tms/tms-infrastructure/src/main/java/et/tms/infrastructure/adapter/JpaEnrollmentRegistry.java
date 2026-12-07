package et.tms.infrastructure.adapter;

import et.tms.application.enrollment.schedule.ScheduleItemDto;
import et.tms.application.enrollment.port.EnrollmentRegistry;
import et.tms.domain.entity.Course;
import et.tms.domain.entity.Enrollment;
import et.tms.domain.entity.Student;
import et.tms.infrastructure.repository.CourseRepository;
import et.tms.infrastructure.repository.EnrollmentRepository;
import et.tms.infrastructure.repository.StudentRepository;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class JpaEnrollmentRegistry implements EnrollmentRegistry {

    private final CourseRepository courses;
    private final StudentRepository students;
    private final EnrollmentRepository enrollments;

    public JpaEnrollmentRegistry(
            CourseRepository courses,
            StudentRepository students,
            EnrollmentRepository enrollments) {

        this.courses = courses;
        this.students = students;
        this.enrollments = enrollments;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean studentExists(long studentId) {
        return students.existsById(studentId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEnrolled(long studentId, long courseId) {
        return enrollments.existsByCourseIdAndStudentId(
                courseId, studentId);
    }

    @Override
    @Transactional
    public long add(long studentId, long courseId) {

        Student student = students.getReferenceById(studentId);
        Course course = courses.getReferenceById(courseId);

        return enrollments.saveAndFlush(
                new Enrollment(student, course, null)).getId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScheduleItemDto> scheduleOf(long studentId) {
        return enrollments.findSchedule(studentId);
    }
}
