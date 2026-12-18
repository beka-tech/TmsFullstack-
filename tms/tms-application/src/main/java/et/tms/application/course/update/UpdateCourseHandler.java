package et.tms.application.course.update;

import et.tms.application.pipeline.RequestHandler;
import et.tms.application.course.port.CachedCourses;
import et.tms.application.enrollment.port.CourseCatalog;
import org.springframework.stereotype.Service;

@Service
public class UpdateCourseHandler
    implements RequestHandler<UpdateCourseCommand, Void> {
  private final CourseCatalog courses;
  private final CachedCourses cache;

  public UpdateCourseHandler(CourseCatalog courses,
      CachedCourses cache) {
    this.courses = courses;
    this.cache = cache;
  }

  @Override
  public Void handle(UpdateCourseCommand command) {
    courses.update(command.id(), new UpdateCourseRequest(
        command.title(), command.maxCapacity()));
    cache.invalidate(); // the write path that teams forget
    return null;
  }
}
