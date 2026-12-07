package et.tms.api;

import et.tms.api.config.PaymentProperties;
import et.tms.application.common.PagedRequest;
// import et.tms.application.course.CourseEnrollmentService;
import et.tms.infrastructure.service.CourseEnrollmentService;

import et.tms.application.course.CourseResponse;
import et.tms.application.course.create.CreateCourseRequest;
import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.application.course.update.UpdateCourseRequest;
import et.tms.application.enrollment.enroll.EnrollStudentCommand;
import et.tms.application.enrollment.enroll.EnrollStudentHandler;
import et.tms.application.enrollment.port.CourseCatalog;
import et.tms.application.enrollment.schedule.GetStudentScheduleHandler;
import et.tms.application.enrollment.schedule.GetStudentScheduleQuery;
import et.tms.application.enrollment.schedule.ScheduleItemDto;
import et.tms.domain.entity.Student;
import et.tms.infrastructure.repository.CourseRepository;
import et.tms.infrastructure.repository.EnrollmentRepository;
import et.tms.infrastructure.repository.StudentRepository;
import et.tms.infrastructure.service.CourseService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TmsApiApplicationTests {

        @Autowired
        MockMvc mvc;
        @Autowired
        CourseService courseService;
        @Autowired
        CourseCatalog courseCatalog;
        @Autowired
        EnrollStudentHandler enrollStudentHandler;
        @Autowired
        GetStudentScheduleHandler studentScheduleHandler;
        @Autowired
        CourseEnrollmentService enrollmentService;
        @Autowired
        CourseRepository courses;
        @Autowired
        StudentRepository students;
        @Autowired
        EnrollmentRepository enrollments;
        @Autowired
        PaymentProperties payments;

        @Test
        void contextDiscoversEntitiesRepositoriesServicesSeedersAndProperties() {
                assertThat(courses.count()).isEqualTo(25);
                assertThat(students.count()).isEqualTo(5);
                assertThat(enrollments.count()).isEqualTo(4);
                assertThat(students.findAll()).allSatisfy(student -> assertThat(student.getLastUpdated()).isNotNull());
                assertThat(payments.gatewayUrl()).isNotBlank();
        }

        @Test
        void repositoryProjectionsResolveApplicationTypes() {
                assertThat(courses.coursesByEnrollmentCount()).hasSize(2);
                assertThat(enrollments.averageGpaPerCourse()).hasSize(2);
                assertThat(students.findSummaries(PageRequest.of(0, 10)).getContent()).hasSize(5);
                assertThat(students.enrollmentCounts()).hasSize(5);
        }

        @Test
        void courseCatalogLookupIncludesEnrollmentCounts() {
                assertThat(courseCatalog.findByCode("CS-101")).hasValueSatisfying(course -> {
                        assertThat(course.code()).isEqualTo("CS-101");
                        assertThat(course.enrollmentCount()).isEqualTo(2);
                });
                assertThat(courseCatalog.findByCode("SEM-101")).hasValueSatisfying(course ->
                        assertThat(course.enrollmentCount()).isZero());
                assertThat(courseCatalog.findByCode("MISSING-COURSE")).isEmpty();
        }

        @Test
        void cqrsHandlersCreateEnrollmentAndProjectStudentSchedule() {
                var student = students.saveAndFlush(new Student(
                                "TMS-CQRS-001", "CQRS Student", new BigDecimal("3.50")));
                var course = courseService.create(new CreateCourseRequest("CQR-901", "CQRS schedule projection", 2));
                var query = new GetStudentScheduleQuery(student.getId());
                assertThat(studentScheduleHandler.handle(query).courses()).isEmpty();

                var created = enrollStudentHandler.handle(new EnrollStudentCommand(student.getId(), course.code()))
                                .match(value -> value, error -> {
                                        throw new AssertionError("Enrollment failed: " + error);
                                });

                assertThat(created.enrollmentId()).isPositive();
                assertThat(created.studentId()).isEqualTo(student.getId());
                assertThat(created.courseCode()).isEqualTo(course.code());
                var schedule = studentScheduleHandler.handle(query);
                assertThat(schedule.studentId()).isEqualTo(student.getId());
                assertThat(schedule.courses()).containsExactly(new ScheduleItemDto(course.code(), course.title()));
        }

        @Test
        void courseCrudAndSearchWorkAcrossModules() throws Exception {
                String location = mvc.perform(post("/api/courses")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"code":"TST-999","title":"Module integration","maxCapacity":3}
                                                """))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andExpect(jsonPath("$.enrollmentCount").value(0))
                                .andReturn().getResponse().getHeader("Location");

                mvc.perform(get(location))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.code").value("TST-999"))
                                .andExpect(jsonPath("$.links", hasSize(5)));
                mvc.perform(get("/api/courses")
                                .param("search", "TST-999").param("pageSize", "100")
                                .param("orderBy", "MAXCAPACITY").param("descending", "true"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.items", hasSize(1)))
                                .andExpect(jsonPath("$.items[0].code").value("TST-999"))
                                .andExpect(jsonPath("$.totalCount").value(1))
                                .andExpect(jsonPath("$.pageSize").value(50));
                mvc.perform(put(location).contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"title":"Updated integration","maxCapacity":4}
                                                """))
                                .andExpect(status().isNoContent());
                mvc.perform(get(location))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.title").value("Updated integration"))
                                .andExpect(jsonPath("$.maxCapacity").value(4));
                mvc.perform(delete(location)).andExpect(status().isNoContent());
                mvc.perform(get(location)).andExpect(status().isNotFound());
        }

        @Test
        void v1CourseListingPreservesFlatPagedResponse() throws Exception {
                var course = courseService.create(new CreateCourseRequest("VER-901", "Versioned course listing", 3));

                mvc.perform(get("/api/v1/courses").param("search", course.code()))
                                .andExpect(status().isOk())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.items", hasSize(1)))
                                .andExpect(jsonPath("$.items[0].id").value(course.id()))
                                .andExpect(jsonPath("$.items[0].code").value(course.code()))
                                .andExpect(jsonPath("$.items[0].title").value(course.title()))
                                .andExpect(jsonPath("$.items[0].maxCapacity").value(3))
                                .andExpect(jsonPath("$.items[0].enrollmentCount").value(0))
                                .andExpect(jsonPath("$.totalCount").value(1))
                                .andExpect(jsonPath("$.page").value(1))
                                .andExpect(jsonPath("$.pageSize").value(20))
                                .andExpect(jsonPath("$.totalPages").value(1))
                                .andExpect(jsonPath("$.hasPrevious").value(false))
                                .andExpect(jsonPath("$.hasNext").value(false));
        }

        @Test
        void courseSearchPreservesPagingSortingAndStableTies() {
                var first = courseService.create(new CreateCourseRequest("PGT-901", "Paging Alpha", 3));
                var second = courseService.create(new CreateCourseRequest("PGT-902", "Paging Alpha", 1));
                var third = courseService.create(new CreateCourseRequest("PGT-903", "Paging Beta", 2));

                var page = courseService.search(new PagedRequest(2, 1, "PGT-", "unknown", true));
                assertThat(page.items()).extracting(CourseResponse::id).containsExactly(first.id());
                assertThat(page.totalCount()).isEqualTo(3);
                assertThat(page.totalPages()).isEqualTo(3);
                assertThat(page.hasPrevious()).isTrue();
                assertThat(page.hasNext()).isTrue();

                var last = courseService.search(new PagedRequest(3, 1, "PGT-", "unknown", true));
                assertThat(last.items()).extracting(CourseResponse::id).containsExactly(second.id());
                assertThat(last.hasNext()).isFalse();

                var byCapacity = courseService.search(new PagedRequest(1, 10, "PGT-", "MAXCAPACITY", true));
                assertThat(byCapacity.items()).extracting(CourseResponse::id)
                                .containsExactly(first.id(), third.id(), second.id());
        }

        @Test
        @Transactional(propagation = Propagation.NOT_SUPPORTED)
        void courseUpdatesCommitWithoutCallerTransaction() {
                var created = courseService.create(new CreateCourseRequest("TXN-999", "Before update", 2));
                try {
                        courseService.update(created.id(), new UpdateCourseRequest("After update", 4));

                        var reloaded = courseService.get(created.id());
                        assertThat(reloaded.title()).isEqualTo("After update");
                        assertThat(reloaded.maxCapacity()).isEqualTo(4);
                } finally {
                        courseService.delete(created.id());
                }
        }

        @Test
        void duplicateCourseIsRenderedAsConflict() throws Exception {
                courseService.create(new CreateCourseRequest("TST-999", "Existing course", 2));
                mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"code":"TST-999","title":"Duplicate course","maxCapacity":2}
                                                """))
                                .andExpect(status().isConflict())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.status").value(409))
                                .andExpect(jsonPath("$.title").value("Courses code Already Exists"))
                                .andExpect(jsonPath("$.detail").value(
                                                "A Courses With 'TST-999' is already registered "));
        }

        @Test
        void enrollmentCreationRetrievalAndCapacityChecksWorkAcrossModules() throws Exception {
                var course = courseService.create(new CreateCourseRequest("TST-999", "One seat", 1));
                var studentList = students.findAll();
                String collection = "/api/courses/" + course.id() + "/enrollments";
                String body = "{\"studentId\":" + studentList.get(0).getId() + "}";
                String location = mvc.perform(post(collection)
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andExpect(jsonPath("$.courseId").value(course.id()))
                                .andReturn().getResponse().getHeader("Location");
                mvc.perform(get(location))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.studentId").value(studentList.get(0).getId()));
                mvc.perform(get(collection))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$", hasSize(1)));
                mvc.perform(post(collection).contentType(MediaType.APPLICATION_JSON).content(body))
                                .andExpect(status().isConflict())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.status").value(409))
                                .andExpect(jsonPath("$.title").value("Already Enrolled"));
                mvc.perform(post(collection).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"studentId\":" + studentList.get(1).getId() + "}"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.title").value("Full"))
                                .andExpect(jsonPath("$.detail").value(
                                                "Course 'One seat' has reached its maximum capacity of 1."));
                mvc.perform(get("/api/courses/" + course.id()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.enrollmentCount").value(1))
                                .andExpect(jsonPath("$.links", hasSize(4)));
        }

        @Test
        @Transactional(propagation = Propagation.NOT_SUPPORTED)
        void enrollmentCreationCommitsWithoutCallerTransaction() {
                var course = courseService.create(new CreateCourseRequest("ENR-999", "Enrollment transaction", 2));
                try {
                        var student = students.findAll().getFirst();
                        var created = enrollmentService.enroll(course.id(), student.getId());

                        assertThat(created.id()).isPositive();
                        assertThat(created.enrolledAt()).isNotNull();
                        var reloaded = enrollmentService.get(course.id(), created.id());
                        assertThat(reloaded.id()).isEqualTo(created.id());
                        assertThat(reloaded.courseId()).isEqualTo(course.id());
                        assertThat(reloaded.studentId()).isEqualTo(student.getId());
                        assertThat(reloaded.enrolledAt()).isNotNull();
                        assertThat(enrollmentService.listByCourse(course.id()))
                                        .extracting(EnrollmentResponse::id).containsExactly(created.id());
                        assertThat(courseService.get(course.id()).enrollmentCount()).isEqualTo(1);
                } finally {
                        for (var enrollment : enrollments.findResponsesByCourse(course.id())) {
                                enrollments.deleteById(enrollment.id());
                        }
                        courseService.delete(course.id());
                }
        }

        @Test
        void enrollmentRetrievalAndListingAreScopedToCourse() throws Exception {
                var enrolledCourse = courseService.create(new CreateCourseRequest("ISO-901", "Enrolled course", 2));
                var emptyCourse = courseService.create(new CreateCourseRequest("ISO-902", "Empty course", 2));
                var studentList = students.findAll();
                var first = enrollmentService.enroll(enrolledCourse.id(), studentList.get(0).getId());
                var second = enrollmentService.enroll(enrolledCourse.id(), studentList.get(1).getId());

                assertThat(enrollmentService.listByCourse(enrolledCourse.id()))
                                .extracting(EnrollmentResponse::id).containsExactly(first.id(), second.id());
                assertThat(enrollmentService.listByCourse(emptyCourse.id())).isEmpty();
                mvc.perform(get("/api/courses/" + emptyCourse.id() + "/enrollments/" + first.id()))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Enrollment not found"));
        }

        @Test
        void missingResourcesAreRenderedAsNotFound() throws Exception {
                long missing = Long.MAX_VALUE;
                var course = courseService.create(new CreateCourseRequest("TST-999", "Empty course", 2));
                mvc.perform(get("/api/courses/" + missing))
                                .andExpect(status().isNotFound())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.status").value(404))
                                .andExpect(jsonPath("$.title").value("Course not found"))
                                .andExpect(jsonPath("$.detail").isNotEmpty());
                mvc.perform(put("/api/courses/" + missing)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"title":"Missing course","maxCapacity":2}
                                                """))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Course not found"));
                mvc.perform(delete("/api/courses/" + missing))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Course not found"));
                mvc.perform(get("/api/courses/" + missing + "/enrollments"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Course not found"));
                mvc.perform(get("/api/courses/" + course.id() + "/enrollments/" + missing))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Enrollment not found"))
                                .andExpect(jsonPath("$.detail").value(
                                                "Course %d has no enrollment %d.".formatted(course.id(), missing)));
                mvc.perform(post("/api/courses/" + course.id() + "/enrollments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"studentId\":" + missing + "}"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Student not found"));
                mvc.perform(post("/api/courses/" + missing + "/enrollments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"studentId\":" + missing + "}"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Course not found"))
                                .andExpect(jsonPath("$.detail")
                                                .value("No course exists with id %s.".formatted(missing)));
        }

        @Test
        void capacityCannotBeReducedBelowEnrollment() throws Exception {
                var course = courseService.create(new CreateCourseRequest("TST-999", "Two seats", 2));
                var studentList = students.findAll();
                enrollmentService.enroll(course.id(), studentList.get(0).getId());
                enrollmentService.enroll(course.id(), studentList.get(1).getId());
                mvc.perform(put("/api/courses/" + course.id())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"title":"Two seats","maxCapacity":1}
                                                """))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.title").value("Capacity below current enrollment"));
                assertThat(courseService.get(course.id()).maxCapacity()).isEqualTo(2);
        }

        @Test
        void applicationRequestConstraintsStillProduceFieldErrors() throws Exception {
                mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"code":"invalid","title":"","maxCapacity":0}
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.title").value("Validation failed"))
                                .andExpect(jsonPath("$.errors.code").isArray())
                                .andExpect(jsonPath("$.errors.title").isArray())
                                .andExpect(jsonPath("$.errors.maxCapacity").isArray());
        }
}
