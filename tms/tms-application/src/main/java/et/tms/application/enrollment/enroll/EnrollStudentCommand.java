package et.tms.application.enrollment.enroll;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record EnrollStudentCommand(
    @Positive(message = "Student ID must be a positive number.") long studentId,
    @NotBlank(message = "Course code is required.") @Pattern(regexp = EnrollStudentCommand.COURSE_CODE_PATTERN, message = "Course code must look like CS-101 "
        + "(2-4 capitals, hyphen, 3 digits).") String courseCode) {
  public static final String COURSE_CODE_PATTERN = "^[A-Z]{2,4}-\\d{3}$";
}
