package et.tms.api.controller.v2;

import et.tms.api.course.LinkDto;
import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.list.ListCoursesHandler;
import et.tms.application.course.list.ListCoursesQuery;
import et.tms.infrastructure.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/{version}/courses")
@Tag(name = "Courses v2")
public class CoursesV2Controller {
  private final ListCoursesHandler courses;

  public CoursesV2Controller(ListCoursesHandler courses) {
    this.courses = courses;
  }

  @GetMapping(version = "2.0")
  @Operation(summary = "List courses (v2)", description = "Envelope with data, meta and links.")
  public CourseListV2 list(PagedRequest paging) {
    PagedResponse<CourseResponse> page = courses.handle(new ListCoursesQuery(paging));
    return new CourseListV2(page.items(),
        new CourseListV2.Meta(page.totalCount(), page.page(),
            page.pageSize(), page.totalPages(),
            page.hasNext(), page.hasPrevious()),
        links(page));
  }

  private static List<LinkDto> links(PagedResponse<?> page) {
    List<LinkDto> links = new ArrayList<>();
    links.add(link(page.page(), page.pageSize(), "self"));
    if (page.hasNext()) {
      links.add(link(page.page() + 1, page.pageSize(), "next"));
    }
    if (page.hasPrevious()) {
      links.add(link(page.page() - 1, page.pageSize(), "prev"));
    }
    return links;
  }

  private static LinkDto link(int page, int pageSize, String rel) {
    return new LinkDto(V2Links.page(page, pageSize), rel, "GET");
  }
}