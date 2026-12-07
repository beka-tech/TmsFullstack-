package et.tms.infrastructure.service;

import et.tms.application.common.ConflictException;
import et.tms.application.common.NotFoundException;
import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.infrastructure.repository.CourseRepository;
import et.tms.infrastructure.repository.EnrollmentRepository;
import et.tms.infrastructure.repository.StudentRepository;
import et.tms.domain.entity.Course;
import et.tms.domain.entity.Enrollment;
import et.tms.domain.entity.Student;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CourseEnrollmentService {
    private static final Logger log =
            LoggerFactory.getLogger(CourseEnrollmentService.class);
    private final CourseRepository courses;
    private final StudentRepository students;
    private final EnrollmentRepository enrollments;
    public CourseEnrollmentService(CourseRepository courses,
                                   StudentRepository students,
                                   EnrollmentRepository enrollments) {
        this.courses = courses;
        this.students = students;
        this.enrollments = enrollments;
    }
    @Transactional(readOnly = true)
    public EnrollmentResponse get(long courseId, long id) {
        return enrollments.findResponse(courseId, id).orElseThrow(() ->
                new NotFoundException("Enrollment not found",
                        "Course %d has no enrollment %d."
                                .formatted(courseId, id)));
    }
    @Transactional
    public EnrollmentResponse enroll(long courseId, long studentId) {
        // Apply these gates in order, using application exceptions.
        // 1. courses.findById(courseId) is empty
        // -> 404 "Course not found"

        Course course = courses.findById(courseId)
                .orElseThrow(() -> new NotFoundException(
                        "Course not found",
                        String.format("No course exists with id %s.", courseId)
                ));

        // 2. students.findById(studentId) is empty
        // -> 404 "Student not found"

        Student student = students.findById(studentId)
                .orElseThrow(() -> new NotFoundException(
                        "Student not found", "Student %s not found".formatted(studentId)));


        // 3. enrollments.existsByCourseIdAndStudentId(...) is true
        // -> 409 "Student already enrolled"

        if(enrollments.existsByCourseIdAndStudentId(courseId, studentId)){
            throw new ConflictException("Already Enrolled", "Student is %s Already enrolled in %s Courses ".formatted(studentId, courseId) );
        }

        // 4. enrollments.countByCourseId(courseId)
        // >= course.getMaxCapacity()
        // -> 409 "Course is full"
        // detail: "Course '<title>' has reached its maximum
        // capacity of <n>."

        long enrolled = enrollments.countByCourseId(courseId);

        if ( enrolled >= course.getMaxCapacity()) {
            throw new ConflictException(
                    "Full",
                    String.format(
                            "Course '%s' has reached its maximum capacity of %d.",
                            course.getTitle(),
                            course.getMaxCapacity()
                    )
            );
        }


        Enrollment saved = enrollments.saveAndFlush(
                new Enrollment(student, course, null)
        );

        log.info("Created enrollment id={} courseId={} studentId={}",
                saved.getId(), courseId, studentId);

        return new EnrollmentResponse(
                saved.getId(),
                courseId,
                studentId,
                saved.getEnrolledAt()
        );




//        throw new UnsupportedOperationException("TODO 2");
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> listByCourse(long courseId) {
        // TODO 1: If the course does not exist (courses.existsById), throw
        // new NotFoundException("Course not found",
        // "No course with id <id>.").
        // Otherwise return enrollments.findResponsesByCourse(courseId).
        if(!courses.existsById(courseId)){
            throw new NotFoundException("Course not found","No course with id" + courseId +"is Found" );
        }

        return enrollments.findResponsesByCourse(courseId);
    }


}
