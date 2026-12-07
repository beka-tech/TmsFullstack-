package et.tms.application.course.list;

import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.application.pipeline.RequestHandler;
import et.tms.application.enrollment.port.CourseCatalog;
import org.springframework.stereotype.Service;

@Service
public class ListCoursesHandler implements
    RequestHandler<ListCoursesQuery, PagedResponse<CourseResponse>> {
  private final CourseCatalog courses;

  public ListCoursesHandler(CourseCatalog courses) {
    this.courses = courses;
  }

  @Override
  public PagedResponse<CourseResponse> handle(ListCoursesQuery query) {
    return courses.search(query.paging());
  }
}
