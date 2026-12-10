package et.tms.api.student;

import et.tms.application.student.StudentUseCases;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/students")
public class AdminStudentController {

    private final StudentUseCases students;

    public AdminStudentController(StudentUseCases students) {
        this.students = students;
    }

    @GetMapping("/deleted")
    @PreAuthorize("hasRole('ADMIN')")
    public List<StudentDto> getDeletedStudents() {
        return students.getDeletedStudents().stream()
                .map(StudentDto::from)
                .toList();
    }
}
