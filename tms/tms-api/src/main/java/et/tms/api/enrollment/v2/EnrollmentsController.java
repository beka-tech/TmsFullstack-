package et.tms.api.enrollment.v2;

import et.tms.application.common.EnrollmentError;
import et.tms.application.common.Result;
import et.tms.application.enrollment.enroll.EnrollStudentCommand;
import et.tms.application.enrollment.enroll.EnrollStudentHandler;
import et.tms.application.enrollment.enroll.EnrollmentCreated;
import et.tms.application.enrollment.schedule.GetStudentScheduleHandler;
import et.tms.application.enrollment.schedule.GetStudentScheduleQuery;
import et.tms.application.enrollment.schedule.ScheduleDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

@RestController
@RequestMapping("/api/{version}/enrollments")
@Tag(name = "Enrollments v2")
public class EnrollmentsController {
  private final EnrollStudentHandler enrollStudent;
  private final GetStudentScheduleHandler getSchedule;

  public EnrollmentsController(EnrollStudentHandler enrollStudent,
      GetStudentScheduleHandler getSchedule) {
    this.enrollStudent = enrollStudent;
    this.getSchedule = getSchedule;
  }

  @PostMapping(version = "2.0")
  @Operation(summary = "Enroll a student in a course")
  @ApiResponse(responseCode = "201", description = "Enrolled")
  @ApiResponse(responseCode = "400", description = "Validation failed")
  @ApiResponse(responseCode = "404", description = "Unknown course or student")
  @ApiResponse(responseCode = "409", description = "Course is full or student already enrolled")
  public ResponseEntity<?> enroll(
      @RequestBody EnrollmentRequest request) {
    var command = new EnrollStudentCommand(request.studentId(), request.courseCode());
    return switch (enrollStudent.handle(command)) {
      case Result.Success<EnrollmentCreated, EnrollmentError> ok ->
        created(ok.value());
      case Result.Failure<EnrollmentCreated, EnrollmentError> no ->
        rejected(no.error());
    };
  }

  private static ResponseEntity<EnrollmentCreated> created(
      EnrollmentCreated enrollment) {
    URI location = MvcUriComponentsBuilder.fromMethodName(
        EnrollmentsController.class, "schedule",
        enrollment.studentId())
        .buildAndExpand("v2").toUri();
    return ResponseEntity.created(location).body(enrollment);
  }

  private static ResponseEntity<ProblemDetail> rejected(
      EnrollmentError error) {
    HttpStatus status = switch (error.code()) {
      case "course_not_found", "student_not_found" ->
        HttpStatus.NOT_FOUND;
      case "course_full", "already_enrolled" -> HttpStatus.CONFLICT;
      default -> HttpStatus.BAD_REQUEST;
    };
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(
        status, error.message());
    problem.setTitle("Enrollment rejected");
    problem.setType(URI.create(
        "https://tms.local/errors/" + error.code()));
    return ResponseEntity.status(status).body(problem);
  }

  @GetMapping(path = "/{studentId}/schedule", version = "2.0")
  @Operation(summary = "A student's schedule")
  public ScheduleDto schedule(@PathVariable long studentId) {
    return getSchedule.handle(new GetStudentScheduleQuery(studentId));
  }
}