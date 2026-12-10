package et.tms.infrastructure.service;

import et.tms.application.report.StudentSummary;
import et.tms.application.student.StudentDetails;
import et.tms.application.student.StudentNotFoundException;
import et.tms.application.student.StudentUseCases;
import et.tms.domain.entity.Student;
import et.tms.infrastructure.repository.StudentRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class JpaStudentUseCases implements StudentUseCases {
    private final StudentRepository students;

    public JpaStudentUseCases(StudentRepository students) {
        this.students = students;
    }

    @Override
    public Page<StudentSummary> getStudents(int page) {
        var pageable = PageRequest.of(page - 1, 20, Sort.by("name", "id"));
        return students.findAll(pageable).map(student ->
                new StudentSummary(student.getId(), student.getName(), student.getGpa()));
    }

    @Override
    public StudentDetails findById(long id) {
        return details(requireStudent(id));
    }

    @Override
    @Transactional
    public StudentDetails update(long id, String name, BigDecimal gpa, long version) {
        Student student = requireStudent(id);
        if (student.getVersion() != version) {
            throw new ObjectOptimisticLockingFailureException(Student.class, id);
        }

        student.setName(name);
        student.setGpa(gpa);
        return details(students.saveAndFlush(student));
    }

    @Override
    @Transactional
    public void softDelete(long id) {
        requireStudent(id).setDeleted(true);
    }

    @Override
    public List<StudentDetails> getDeletedStudents() {
        return students.findDeletedForAdmin().stream()
                .map(JpaStudentUseCases::details)
                .toList();
    }

    private Student requireStudent(long id) {
        return students.findById(id).orElseThrow(() -> new StudentNotFoundException(id));
    }

    private static StudentDetails details(Student student) {
        return new StudentDetails(student.getId(), student.getName(), student.getGpa(), student.getVersion());
    }
}
