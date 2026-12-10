package et.tms.api.enrollment.legacy;
import jakarta.validation.constraints.NotBlank;

public record CreateEnrollmentRequest(@NotBlank String studentId,
                                      @NotBlank String courseCode){}

