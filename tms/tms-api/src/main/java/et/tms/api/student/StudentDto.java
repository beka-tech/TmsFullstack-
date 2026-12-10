package et.tms.api.student;

import et.tms.application.student.StudentDetails;
import java.math.BigDecimal;

public record StudentDto(
        Long id,
        String name,
        BigDecimal gpa,
        long version
) {

    static StudentDto from(StudentDetails student) {
        return new StudentDto(
                student.id(),
                student.name(),
                student.gpa(),
                student.version()
        );
    }
}
