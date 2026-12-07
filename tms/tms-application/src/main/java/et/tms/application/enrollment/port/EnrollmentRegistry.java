package et.tms.application.enrollment.port;

import et.tms.application.enrollment.schedule.ScheduleItemDto;
import java.util.List;

/** Everything the enrollment use cases need from the database. */
public interface EnrollmentRegistry {
  boolean studentExists(long studentId);

  boolean isEnrolled(long studentId, long courseId);

  /** Persists the enrollment and returns its id. */
  long add(long studentId, long courseId);

  List<ScheduleItemDto> scheduleOf(long studentId);

}
