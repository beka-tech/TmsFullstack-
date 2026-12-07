package et.tms.api.course;

import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.application.course.enrollment.EnrollStudentRequest;
// import et.tms.application.course.CourseEnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import et.tms.infrastructure.service.CourseEnrollmentService;


import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
@RestController
@RequestMapping("/api/courses/{courseId}/enrollments")
@Tag(name = "Enrollments")
@ApiResponse(responseCode = "500", description = "Unexpected server error",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemDetail.class)))

public class CourseEnrollmentController {
    private final CourseEnrollmentService enrollments;
    public CourseEnrollmentController(CourseEnrollmentService enrollments) {
        this.enrollments = enrollments;
    }



    @GetMapping("/{id}")
    @Operation(summary = "Get a course by ID",
            description = "Returns course details with HATEOAS links. "
                    + "Returns 404 if the course does not exist.")
    @ApiResponse(responseCode = "200",description ="Found")
    @ApiResponse(responseCode = "404",description = "No Such Enrollment found",
            content = @Content(mediaType = "appliction/problem+json",
            schema = @Schema(implementation = ProblemDetail.class)))
    public EnrollmentResponse get(@PathVariable Long courseId,
                                  @PathVariable Long id) {
        return enrollments.get(courseId, id);
    }


    @PostMapping
    @Operation(summary = "Enroll a student in a course",
            description = "Returns 404 if the course or student does not "
                    + "exist, 409 if already enrolled or course is full.")
    @ApiResponse(responseCode = "201", description = "Enrolled",
            content = @Content(schema =
            @Schema(implementation = EnrollmentResponse.class)))
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "404",
            description = "Course or student not found")
    @ApiResponse(responseCode = "409",
            description = "Already enrolled, or the course is full")

    public ResponseEntity<EnrollmentResponse> enroll(
            @PathVariable Long courseId,
            @Valid @RequestBody EnrollStudentRequest request) {

        EnrollmentResponse response =
                enrollments.enroll(courseId, request.studentId());

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public List<EnrollmentResponse> list(@PathVariable Long courseId){
        return enrollments.listByCourse(courseId);
    }

}
