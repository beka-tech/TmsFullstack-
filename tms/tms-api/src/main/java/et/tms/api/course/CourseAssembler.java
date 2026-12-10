package et.tms.api.course;

import et.tms.api.enrollment.v2.EnrollmentsController;
import et.tms.application.course.CourseResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;


    @Component
    public class CourseAssembler {

        public CourseDetail detail(CourseResponse course) {

            Long id = course.id();

            // 1. Derive paths from controller mappings.
            String self = path(
                    CourseController.class, "get", id
            );

            String enrollments = path(
                    CourseEnrollmentController.class, "list", id
            );

            // 2. Build the standard resource links.
            List<LinkDto> links = new ArrayList<>();

            links.add(new LinkDto("self", "GET", self));

            links.add(new LinkDto("update", "PUT", self));

            links.add(new LinkDto("delete", "DELETE", self));

            links.add(new LinkDto(
                    "enrollments", "GET", enrollments
            ));

            // 3. Advertise enrollment only when capacity allows.
            if (course.hasRoom()) {
                String enroll = MvcUriComponentsBuilder
                        .fromMethodName(EnrollmentsController.class, "enroll", (Object) null)
                        .buildAndExpand("v2")
                        .getPath();
                links.add(new LinkDto(enroll, "enroll", "POST"));
            }

            // 4. Return data with immutable links.
            return new CourseDetail(
                    course.id(),
                    course.code(),
                    course.title(),
                    course.maxCapacity(),
                    course.enrollmentCount(),
                    List.copyOf(links)
            );
        }

        private static String path(
                Class<?> controller,
                String method,
                Object... args) {

            return MvcUriComponentsBuilder
                    .fromMethodName(controller, method, args)
                    .build()
                    .getPath();
        }
    }

