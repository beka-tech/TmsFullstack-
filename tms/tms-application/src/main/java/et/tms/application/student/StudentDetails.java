package et.tms.application.student;

import java.math.BigDecimal;

public record StudentDetails(Long id, String name, BigDecimal gpa, long version) {}
