package et.tms.application.student;

import et.tms.application.report.StudentSummary;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;

public interface StudentUseCases {
    // The legacy student listing serializes Spring Data's page metadata.
    Page<StudentSummary> getStudents(int page);

    StudentDetails findById(long id);

    StudentDetails update(long id, String name, BigDecimal gpa, long version);

    void softDelete(long id);

    List<StudentDetails> getDeletedStudents();
}
