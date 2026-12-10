package et.tms.api.enrollment.v2;

import et.tms.application.enrollment.enroll.EnrollStudentCommand;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "EnrollStudentCommand")
public record EnrollmentRequest(
    @Schema(minimum = "1") long studentId,
    @Schema(pattern = EnrollStudentCommand.COURSE_CODE_PATTERN, requiredMode = Schema.RequiredMode.REQUIRED)
    String courseCode) {
}
