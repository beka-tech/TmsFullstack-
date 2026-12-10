package et.tms.api.student;

import et.tms.application.report.StudentSummary;
import et.tms.application.student.StudentUseCases;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentUseCases students;

    public StudentController(StudentUseCases students) {
        this.students = students;
    }

    @GetMapping
    public Page<StudentSummary> getStudents(
            @RequestParam(defaultValue = "1") int page
    ) {
        if (page < 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be at least 1"
            );
        }

        return students.getStudents(page);
    }

    @GetMapping("/{id}")
    public StudentDto getStudent(@PathVariable long id) {
        return StudentDto.from(students.findById(id));
    }

    @PutMapping("/{id}")
    public StudentDto updateStudent(
            @PathVariable long id,
            @Valid @RequestBody UpdateStudentRequest request
    ) {
        return StudentDto.from(students.update(id, request.name(), request.gpa(), request.version()));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable long id) {
        students.softDelete(id);
    }

}
