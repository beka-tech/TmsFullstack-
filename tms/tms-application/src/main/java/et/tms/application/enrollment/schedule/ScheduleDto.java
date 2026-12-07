package et.tms.application.enrollment.schedule;

import java.util.List;

public record ScheduleDto(long studentId, List<ScheduleItemDto> courses) {
}
