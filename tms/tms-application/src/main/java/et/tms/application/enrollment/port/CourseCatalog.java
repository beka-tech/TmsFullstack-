package et.tms.application.enrollment.port;

import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.update.UpdateCourseRequest;
import java.util.Optional;

/** The source of truth for courses. Implemented in Infrastructure. */
public interface CourseCatalog {
  Optional<CourseResponse> findByCode(String code);

  PagedResponse<CourseResponse> search(PagedRequest request);

  void update(long id, UpdateCourseRequest request);
}