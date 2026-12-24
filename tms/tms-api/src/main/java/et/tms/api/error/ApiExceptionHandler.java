package et.tms.api.error;

import et.tms.api.ratelimit.RateLimitExceededException;
import et.tms.application.common.ApplicationException;
import et.tms.application.common.CapacityExceededException;
import et.tms.application.common.ConflictException;
import et.tms.application.common.NotFoundException;
import et.tms.application.pipeline.RequestValidationException;
import et.tms.application.student.StudentNotFoundException;

import org.aspectj.lang.annotation.After;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RestControllerAdvice

public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleApplicationNotFound(NotFoundException ex) {
        return applicationProblem(HttpStatus.NOT_FOUND, ex);
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleApplicationConflict(ConflictException ex) {
        return applicationProblem(HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler(CapacityExceededException.class)
    ResponseEntity<ProblemDetail> full(CapacityExceededException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "5")
                .body(applicationProblem(HttpStatus.SERVICE_UNAVAILABLE, ex));
    }

    private static ProblemDetail applicationProblem(
            HttpStatus status, ApplicationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.detail());
        problem.setTitle(ex.title());
        return problem;
    }

    @ExceptionHandler(TmsDatabaseException.class)
    public ProblemDetail handleDatabaseException(TmsDatabaseException ex) {
        log.error("Enrollment database is unavailable ", ex);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The enrollment database is temporarily unavailable.");

        problem.setTitle("Database unavailable");

        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(Exception ex) {
        log.error("Unexpected error occurred ", ex);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An Unexpected error occurred ");

        problem.setTitle("Internal server error");

        return problem;
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(
            ObjectOptimisticLockingFailureException ex) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Student was modified. Fetch the latest version and retry.");

        problem.setTitle("Concurrent modification");

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(problem);
    }

    @ExceptionHandler(StudentNotFoundException.class)
    public ProblemDetail handleNotFound(
            StudentNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                ex.getMessage());
    }

    @ExceptionHandler(RequestValidationException.class)
    public ProblemDetail handleRequestValidation(RequestValidationException ex) {
        Map<String, List<String>> errors = new TreeMap<>();
        for (var violation : ex.getConstraintViolations()) {
            errors.computeIfAbsent(violation.getPropertyPath().toString(), field -> new ArrayList<>())
                    .add(violation.getMessage());
        }
        return validationProblem(ProblemDetail.forStatus(HttpStatus.BAD_REQUEST), errors);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = validationProblem(ex.getBody(), fieldErrors(ex));
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    private static ProblemDetail validationProblem(ProblemDetail problem, Map<String, List<String>> errors) {
        problem.setTitle("Validation failed");
        problem.setDetail("One or more fields are invalid.");
        problem.setProperty("errors", errors);
        return problem;
    }

    private static Map<String, List<String>> fieldErrors(
            MethodArgumentNotValidException ex) {
        Map<String, List<String>> errors = new TreeMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.computeIfAbsent(error.getField(), field -> new ArrayList<>())
                    .add(error.getDefaultMessage());
        }
        return errors;
    }

    @ExceptionHandler(RateLimitExceededException.class)
    ResponseEntity<ProblemDetail> tooMany(RateLimitExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Too many requests");
        problem.setType(URI.create(
                "https://tms.local/errors/rate_limit_exceeded"));
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER,
                        String.valueOf(ex.retryAfterSeconds()))
                .body(problem);
    }
}
