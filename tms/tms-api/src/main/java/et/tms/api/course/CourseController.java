package et.tms.api.course;

import et.tms.application.course.CourseResponse;
import et.tms.application.course.create.CreateCourseRequest;
import et.tms.application.course.update.UpdateCourseRequest;
import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseService;
import et.tms.application.course.list.ListCoursesHandler;
import et.tms.application.course.list.ListCoursesQuery;
import et.tms.application.course.port.CachedCourses;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/courses")
@Tag(name = "Courses")
@ApiResponse(responseCode = "500", description = "Unexpected server error", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))

public class CourseController {
        private final CourseService courses;
        private final ListCoursesHandler listCourses;
        private final CourseAssembler assembler;
        private final CachedCourses cache;

        public CourseController(CourseService courses, ListCoursesHandler listCourses, CourseAssembler assembler,
                        CachedCourses cache) {
                this.courses = courses;
                this.listCourses = listCourses;
                this.assembler = assembler;
                this.cache = cache;
        }

        @GetMapping
        @Operation(summary = "List courses with pagination", description = "Returns a paginated, optionally filtered "
                        + "list of TMS courses. pageSize is capped at 50.")
        @ApiResponse(responseCode = "200", description = "One page of courses")
        public PagedResponse<CourseResponse> list(PagedRequest request) {
                return listCourses.handle(new ListCoursesQuery(request));
        }

        @GetMapping("/{id}")
        @Operation(summary = "Get a course by ID", description = "Returns course details with HATEOAS links. "
                        + "Returns 404 if the course does not exist.")
        @ApiResponse(responseCode = "200", description = "Course with links")
        @ApiResponse(responseCode = "404", description = "No such course", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        public CourseDetail get(@PathVariable Long id) {
                return assembler.detail(courses.get(id));
        }

        @PostMapping
        @Operation(summary = "Create a new course", description = "Creates a course with a unique code. "
                        + "Returns 409 if the course code already exists.")
        @ApiResponse(responseCode = "201", description = "Created", content = @Content(schema = @Schema(implementation = CourseResponse.class)))
        @ApiResponse(responseCode = "400", description = "Validation failed", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        @ApiResponse(responseCode = "409", description = "Code already exists", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        public ResponseEntity<CourseResponse> create(
                        @Valid @RequestBody CreateCourseRequest request) {
                CourseResponse created = courses.create(request);
                URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                                .path("/{id}").buildAndExpand(created.id()).toUri();
                return ResponseEntity.created(location).body(created);
        }

        @PutMapping("/{id}")
        @Operation(summary = "Update an existing course", description = "Updates a course by ID. "
                        + "Returns 404 if the course does not exist and "
                        + "409 if the course code already exists.")
        @ApiResponse(responseCode = "200", description = "Updated", content = @Content(schema = @Schema(implementation = CourseResponse.class)))
        @ApiResponse(responseCode = "400", description = "Validation failed", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        @ApiResponse(responseCode = "404", description = "Course not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        @ApiResponse(responseCode = "409", description = "Code already exists", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        public ResponseEntity<Void> update(@PathVariable Long id,
                        @Valid @RequestBody UpdateCourseRequest request) {
                courses.update(id, request);
                cache.invalidate();
                return ResponseEntity.noContent().build();
        }

        @DeleteMapping("/{id}")
        @Operation(summary = "Delete an existing course", description = "Deletes a course by ID. "
                        + "Returns 404 if the course does not exist.")
        @ApiResponse(responseCode = "204", description = "Deleted successfully")
        @ApiResponse(responseCode = "404", description = "Course not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
        public ResponseEntity<Void> delete(@PathVariable Long id) {
                courses.delete(id);
                cache.invalidate();
                return ResponseEntity.noContent().build();
        }

}
