package et.tms.application.course.port;

import et.tms.domain.entity.Student;

import java.util.Optional;

public interface StudentRepository {
    Optional<Student> findById(long id);
}
