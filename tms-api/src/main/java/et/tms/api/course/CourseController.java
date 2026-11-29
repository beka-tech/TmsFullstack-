package et.tms.api.course;
import et.tms.api.common.PagedRequest;
import et.tms.api.common.PagedResponse;
import et.tms.api.entity.Course;
import java.net.URI;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
@RestController
@RequestMapping("/api/courses")
public class CourseController {
    private final CourseService courses;
    private final CourseAssembler assembler;

    public CourseController(CourseService courses, CourseAssembler assembler) {
        this.courses = courses;
        this.assembler = assembler;

    }

    @GetMapping
    public PagedResponse<CourseResponse> list(PagedRequest request) {
        return courses.search(request);
    }



    @GetMapping("/{id}")
    public CourseDetail get(@PathVariable Long id) {
        return assembler.detail(courses.get(id));
    }



    @PostMapping
    public ResponseEntity<CourseResponse> create(
            @Valid @RequestBody CreateCourseRequest request) {
        CourseResponse created = courses.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> update(@PathVariable Long id,
                                       @Valid @RequestBody UpdateCourseRequest request){
        courses.update(id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable  Long id) {
        courses.delete(id);
        return ResponseEntity.noContent().build();
    }

}
