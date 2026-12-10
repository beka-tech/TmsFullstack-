package et.tms.application.course.port;

import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.domain.entity.Course;

import java.util.Optional;

public interface CourseRepository {
    boolean existsByCode(String code);

    boolean existsById(long id);

    Optional<Course> findById(long id);

    Optional<CourseResponse> findResponseById(long id);

    Optional<CourseResponse> findResponseByCode(String code);

    Course save(Course course);

    PagedResponse<CourseResponse> search(PagedRequest request);

    void delete(Course course);
}
