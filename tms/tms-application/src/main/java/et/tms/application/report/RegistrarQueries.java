package et.tms.application.report;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Slice;

public interface RegistrarQueries {
    long activeStudentCount(BigDecimal minimumGpa);

    List<CourseEnrollmentCount> enrollmentCounts();

    List<CourseAverageGpa> averageGpa();

    List<String> withoutEnrollmentsSubquery();

    List<String> withoutEnrollmentsLeftJoin();

    // The legacy registrar listing serializes Spring Data's slice metadata.
    Slice<StudentSummary> getStudents(int page);
}
