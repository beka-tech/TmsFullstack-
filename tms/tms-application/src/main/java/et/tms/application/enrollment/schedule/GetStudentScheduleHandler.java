package et.tms.application.enrollment.schedule;

import et.tms.application.pipeline.RequestHandler;
import et.tms.application.enrollment.port.EnrollmentRegistry;
import org.springframework.stereotype.Service;

@Service
public class GetStudentScheduleHandler
    implements RequestHandler<GetStudentScheduleQuery, ScheduleDto> {
  private final EnrollmentRegistry enrollments;

  public GetStudentScheduleHandler(EnrollmentRegistry enrollments) {
    this.enrollments = enrollments;
  }

  @Override
  public ScheduleDto handle(GetStudentScheduleQuery query) {
    return new ScheduleDto(query.studentId(),
        enrollments.scheduleOf(query.studentId()));
  }
}
