package et.tms.api.controller.v2;

import et.tms.api.course.LinkDto;
import et.tms.application.course.CourseResponse;
import java.util.List;

/** The v2 envelope: rows in data, paging in meta, hints in links. */
public record CourseListV2(List<CourseResponse> data, Meta meta,
    List<LinkDto> links) {
  public record Meta(long totalCount, int page, int pageSize,
      int totalPages, boolean hasNext,
      boolean hasPrevious) {
  }
}