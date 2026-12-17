package et.tms.application.course.port;

import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;

/** Read-through cache in front of the catalog (Infrastructure). */
public interface CachedCourses {
  /** Throws NotFoundException when the code is unknown. */
  CourseResponse byCode(String code);

  PagedResponse<CourseResponse> page(PagedRequest request);

  /** Call from every write path that changes what the cache holds. */
  void invalidate();
}
