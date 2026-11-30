package et.tms.api.course;
import java.util.List;
public record CourseDetail(Long id, String code, String title,
                           int maxCapacity, long enrollmentCount,
                           List<LinkDto> links) {}
