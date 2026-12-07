package et.tms.api.controller.v1;

import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.list.ListCoursesHandler;
import et.tms.application.course.list.ListCoursesQuery;
import et.tms.infrastructure.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The contract tablets already depend on. Frozen: no renamed fields,
 * no new required fields, no removed fields.
 */
@RestController
@RequestMapping("/api/{version}/courses")
@Tag(name = "Courses v1 (deprecated)")
public class CoursesV1Controller {
  private final ListCoursesHandler courses;

  public CoursesV1Controller(ListCoursesHandler courses) {
    this.courses = courses;
  }

  @GetMapping(version = "1.0")
  @Operation(summary = "List courses (v1, deprecated)", description = "Paged list with items and paging fields at "
      + "the JSON root. Use /api/v2/courses instead.", deprecated = true)
  public PagedResponse<CourseResponse> list(PagedRequest paging) {
    // return courses.search(paging);
    return courses.handle(new ListCoursesQuery(paging));
  }
}
