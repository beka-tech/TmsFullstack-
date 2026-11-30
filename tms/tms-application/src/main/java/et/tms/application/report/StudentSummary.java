package et.tms.application.report;

import java.math.BigDecimal;

public record StudentSummary(
        Long id,
        String name,
        BigDecimal gpa
) {

}
