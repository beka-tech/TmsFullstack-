package et.tms.application.course;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record EnrollStudentRequest(

        @NotNull
        @Positive
        Long studentId
) {
}
