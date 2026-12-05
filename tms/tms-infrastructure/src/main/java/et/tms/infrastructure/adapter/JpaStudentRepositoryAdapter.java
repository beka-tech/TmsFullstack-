package et.tms.infrastructure.adapter;

import et.tms.domain.entity.Student;
import et.tms.infrastructure.repository.StudentRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaStudentRepositoryAdapter implements et.tms.application.course.port.StudentRepository {
    private final StudentRepository students;

    public JpaStudentRepositoryAdapter(StudentRepository students) {
        this.students = students;
    }

    @Override
    public Optional<Student> findById(long id) {
        return students.findById(id);
    }
}
