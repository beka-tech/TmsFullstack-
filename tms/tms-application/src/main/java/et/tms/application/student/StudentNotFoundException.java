package et.tms.application.student;

public final class StudentNotFoundException extends RuntimeException {
    public StudentNotFoundException(long id) {
        super("Student not found with id: " + id);
    }
}
