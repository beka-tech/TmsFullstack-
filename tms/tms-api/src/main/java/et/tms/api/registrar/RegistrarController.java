package et.tms.api.registrar;

import et.tms.application.report.CourseAverageGpa;
import et.tms.application.report.CourseEnrollmentCount;
import et.tms.application.report.RegistrarQueries;
import et.tms.application.report.StudentSummary;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/registrar")
public class RegistrarController {

    private final RegistrarQueries registrar;

    public RegistrarController(RegistrarQueries registrar) {
        this.registrar = registrar;
    }

    @GetMapping("/students/active-count")
    public long activeStudentCount(@RequestParam(defaultValue = "3.0") BigDecimal minimumGpa) {
        return registrar.activeStudentCount(minimumGpa);
    }

    @GetMapping("/courses/enrollment-counts")
    public List<CourseEnrollmentCount> enrollmentCounts() {
        return registrar.enrollmentCounts();
    }

    @GetMapping("/courses/average-gpa")
    public List<CourseAverageGpa> averageGpa() {
        return registrar.averageGpa();
    }

    @GetMapping("/students/without-enrollments/subquery")
    public List<String> withoutEnrollmentsSubquery() {
        return registrar.withoutEnrollmentsSubquery();
    }

    @GetMapping("/students/without-enrollments/left-join")
    public List<String> withoutEnrollmentsLeftJoin() {
        return registrar.withoutEnrollmentsLeftJoin();
    }

    @GetMapping("/students")
    public Slice<StudentSummary> getStudents(
            @RequestParam(defaultValue = "1") int page
    ) {
        if (page < 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be at least 1"
            );
        }

        return registrar.getStudents(page);
    }

    @GetMapping("/courses/top")
    public List<CourseEnrollmentCount> getTopCourses() {
        return registrar.enrollmentCounts();
    }
}

