package et.tms.application.course.list;

import et.tms.application.pipeline.RequestHandler;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.port.CachedCourses;
import org.springframework.stereotype.Service;

@Service
public class GetCourseHandler
    implements RequestHandler<GetCourseQuery, CourseResponse> {
  private final CachedCourses cache;

  public GetCourseHandler(CachedCourses cache) {
    this.cache = cache;
  }

  @Override
  public CourseResponse handle(GetCourseQuery query) {
    return cache.byCode(query.code());
  }
}
