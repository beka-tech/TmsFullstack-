package et.tms.api.student;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record UpdateStudentRequest(

        @NotBlank
        String name,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("4.0")
        BigDecimal gpa,

        @NotNull
        Long version
) {}
