package et.tms.application.course;

import et.tms.application.common.ConflictException;
import et.tms.application.common.NotFoundException;
import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.create.CreateCourseRequest;
import et.tms.application.course.port.CourseRepository;
import et.tms.application.course.port.EnrollmentCounter;
import et.tms.application.course.update.UpdateCourseRequest;
import et.tms.application.enrollment.port.CourseCatalog;
import et.tms.domain.entity.Course;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class CourseService implements CourseCatalog {

    private static final Logger log = LoggerFactory.getLogger(CourseService.class);
    private final CourseRepository courses;
    private final EnrollmentCounter enrollments;

    public CourseService(CourseRepository courses, EnrollmentCounter enrollments) {
        this.courses = courses;
        this.enrollments = enrollments;
    }

    @Transactional(readOnly = true)
    public CourseResponse get(long id) {
        return courses.findResponseById(id).orElseThrow(() -> new NotFoundException(
                "Course not found",
                "Course with Id " + id + "does not exit"));
    }

    @Transactional
    public CourseResponse create(CreateCourseRequest request) {

        if (courses.existsByCode(request.code())) {
            throw new ConflictException("Courses code Already Exists",
                    "A Courses With '%s' is already registered ".formatted(request.code()));
        }

        Course saved = courses.save(new Course(
                request.code(), request.title(), request.maxCapacity()));
        log.info("Created course {} ({})", saved.getId(), saved.getCode());
        return get(saved.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<CourseResponse> search(PagedRequest request) {
        return courses.search(request);
    }

    @Override
    @Transactional
    public void update(long id, UpdateCourseRequest request) {
        Course course = courses.findById(id)
                .orElseThrow(() -> new NotFoundException("Course not found", "Course with Id" + id + "Dose not exit "));
        long enrolled = enrollments.countByCourseId(id);
        if (request.maxCapacity() < enrolled) {
            throw new ConflictException("Capacity below current enrollment",
                    ("Course '%s' already has %d students, so "
                            + "maxCapacity cannot be %d.")
                            .formatted(course.getCode(), enrolled,
                                    request.maxCapacity()));
        }
        course.setTitle(request.title());
        course.setMaxCapacity(request.maxCapacity());
        courses.save(course);
    }

    @Transactional
    public void delete(long id) {
        Course course = courses.findById(id)
                .orElseThrow(() -> new NotFoundException(
                        "Course not found",
                        "Course with this Id " + id + "Dose not Exitst "));
        courses.delete(course);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CourseResponse> findByCode(String code) {
        return courses.findResponseByCode(code);
    }

}
