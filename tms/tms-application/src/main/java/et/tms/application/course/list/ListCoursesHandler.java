package et.tms.application.course.list;

import et.tms.application.common.PagedResponse;
import et.tms.application.common.PagedResponse;
import et.tms.application.pipeline.RequestHandler;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.port.CachedCourses;
import org.springframework.stereotype.Service;

@Service
public class ListCoursesHandler implements
    RequestHandler<ListCoursesQuery, PagedResponse<CourseResponse>> {
  private final CachedCourses cache;

  public ListCoursesHandler(CachedCourses cache) {
    this.cache = cache;
  }

  @Override
  public PagedResponse<CourseResponse> handle(ListCoursesQuery query) {
    return cache.page(query.paging());
  }
}
