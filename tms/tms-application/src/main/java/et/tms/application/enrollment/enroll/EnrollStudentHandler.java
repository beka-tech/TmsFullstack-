package et.tms.application.enrollment.enroll;

import et.tms.application.common.EnrollmentError;
import et.tms.application.common.Result;
import et.tms.application.course.CourseResponse;
import et.tms.application.pipeline.RequestHandler;
import et.tms.application.enrollment.port.CourseCatalog;
import et.tms.application.enrollment.port.EnrollmentRegistry;
import org.springframework.stereotype.Service;

@Service
public class EnrollStudentHandler
    implements RequestHandler<EnrollStudentCommand, Result<EnrollmentCreated, EnrollmentError>> {
  private final CourseCatalog courses;
  private final EnrollmentRegistry enrollments;

  public EnrollStudentHandler(CourseCatalog courses,
      EnrollmentRegistry enrollments) {
    this.courses = courses;
    this.enrollments = enrollments;
  }

  @Override
  public Result<EnrollmentCreated, EnrollmentError> handle(
      EnrollStudentCommand command) {
    CourseResponse course = courses.findByCode(command.courseCode())
        .orElse(null);
    if (course == null) {
      return Result.failure(
          EnrollmentError.courseNotFound(command.courseCode()));
    }
    if (!enrollments.studentExists(command.studentId())) {
      return Result.failure(
          EnrollmentError.studentNotFound(command.studentId()));
    }
    if (enrollments.isEnrolled(command.studentId(), course.id())) {
      return Result.failure(EnrollmentError.alreadyEnrolled(
          command.studentId(), course.code()));
    }
    if (!course.hasRoom()) {
      return Result.failure(EnrollmentError.courseFull(
          course.title(), course.maxCapacity()));
    }
    long id = enrollments.add(command.studentId(), course.id());
    return Result.success(new EnrollmentCreated(
        id, command.studentId(), course.code()));
  }
}
