package et.tms.api.course;

import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.infrastructure.persistence.CourseEnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/courses/{courseId}/enrollments")
@Tag(name = "Enrollments")
@ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class CourseEnrollmentController {
    private final CourseEnrollmentService enrollments;

    public CourseEnrollmentController(CourseEnrollmentService enrollments) {
        this.enrollments = enrollments;
    }

    @GetMapping
    @Operation(summary = "List enrollments for a course", description = "Bounded by the course's maxCapacity "
            + "(at most 200 rows), so it is not paginated.")
    @ApiResponse(responseCode = "200", description = "The enrollments")
    @ApiResponse(responseCode = "404", description = "No such course")
    public List<EnrollmentResponse> list(@PathVariable Long courseId) {
        return enrollments.listByCourse(courseId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one enrollment for a course")
    @ApiResponse(responseCode = "200", description = "The enrollment")
    @ApiResponse(responseCode = "404", description = "No such enrollment")
    public EnrollmentResponse get(@PathVariable Long courseId,
            @PathVariable Long id) {
        return enrollments.get(courseId, id);
    }
}
