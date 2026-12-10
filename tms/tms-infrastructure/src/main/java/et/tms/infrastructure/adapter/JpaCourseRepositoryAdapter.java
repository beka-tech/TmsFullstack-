package et.tms.infrastructure.adapter;

import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.domain.entity.Course;
import et.tms.infrastructure.repository.CourseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Repository
public class JpaCourseRepositoryAdapter implements et.tms.application.course.port.CourseRepository {
    // Only approved entity properties may be used in database sorting.
    private static final Map<String, String> SORTABLE = Map.of(
            "title", "title", "code", "code", "maxcapacity", "maxCapacity");

    private final CourseRepository courses;

    public JpaCourseRepositoryAdapter(CourseRepository courses) {
        this.courses = courses;
    }

    @Override
    public boolean existsByCode(String code) {
        return courses.existsByCode(code);
    }

    @Override
    public boolean existsById(long id) {
        return courses.existsById(id);
    }

    @Override
    public Optional<Course> findById(long id) {
        return courses.findById(id);
    }

    @Override
    public Optional<CourseResponse> findResponseById(long id) {
        return courses.findResponseById(id);
    }

    @Override
    public Optional<CourseResponse> findResponseByCode(String code) {
        return courses.findResponseByCode(code);
    }

    @Override
    public Course save(Course course) {
        return courses.saveAndFlush(course);
    }

    @Override
    public PagedResponse<CourseResponse> search(PagedRequest request) {
        String key = request.orderBy().toLowerCase(Locale.ROOT);
        String property = SORTABLE.getOrDefault(key, "title");
        Sort.Direction direction = request.descending()
                ? Sort.Direction.DESC : Sort.Direction.ASC;
        // Keep pages stable when several courses share the same sort value.
        Sort sort = Sort.by(new Sort.Order(direction, property), Sort.Order.asc("id"));
        PageRequest pageable = PageRequest.of(request.page() - 1, request.pageSize(), sort);
        Page<CourseResponse> page = courses.search(request.search(), pageable);
        return PagedResponse.of(page.getContent(), page.getTotalElements(),
                request.page(), request.pageSize());
    }

    @Override
    public void delete(Course course) {
        courses.delete(course);
    }
}
