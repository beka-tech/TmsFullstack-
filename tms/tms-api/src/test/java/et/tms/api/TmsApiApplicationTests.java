package et.tms.api;

import com.jayway.jsonpath.JsonPath;
import et.tms.api.config.PaymentProperties;
import et.tms.api.ratelimit.ApiKeyResolver;
import et.tms.api.ratelimit.ApiKeyTier;
import et.tms.application.common.PagedRequest;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.CourseService;
import et.tms.application.course.create.CreateCourseRequest;
import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.application.course.update.UpdateCourseRequest;
import et.tms.application.enrollment.enroll.EnrollStudentCommand;
import et.tms.application.enrollment.enroll.EnrollStudentHandler;
import et.tms.application.enrollment.enroll.EnrollmentCreated;
import et.tms.application.enrollment.port.CourseCatalog;
import et.tms.application.enrollment.schedule.GetStudentScheduleHandler;
import et.tms.application.enrollment.schedule.GetStudentScheduleQuery;
import et.tms.application.enrollment.schedule.ScheduleItemDto;
import et.tms.domain.entity.Student;
import et.tms.infrastructure.persistence.CourseEnrollmentService;
import et.tms.infrastructure.repository.CourseRepository;
import et.tms.infrastructure.repository.EnrollmentRepository;
import et.tms.infrastructure.repository.StudentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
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
        @MockitoBean
        ApiKeyResolver apiKeyResolver;

        @BeforeEach
        void isolateAnonymousClient(TestInfo test) {
                // Database rollbacks do not reset the interceptor's in-memory buckets.
                var client = new ApiKeyResolver.Client("test:" + test.getDisplayName(), ApiKeyTier.ANONYMOUS);
                when(apiKeyResolver.resolve(any())).thenReturn(client);
        }

        @Test
        void anonymousClientIsRateLimitedWithinOneTest() throws Exception {
                for (int i = 0; i < ApiKeyTier.ANONYMOUS.capacity(); i++) {
                        mvc.perform(get("/api/v2/courses/CS-101")).andExpect(status().isOk());
                }
                mvc.perform(get("/api/students"))
                                .andExpect(status().isTooManyRequests())
                                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                                .andExpect(jsonPath("$.type").value("https://tms.local/errors/rate_limit_exceeded"));
        }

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

                var created = createEnrollment(student.getId(), course.code());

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
                                .andExpect(jsonPath("$.links", hasSize(5)))
                                .andExpect(jsonPath("$.links[?(@.rel == 'enroll' && @.method == 'POST')].href",
                                                hasItem("/api/v2/enrollments")));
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
                                .andExpect(header().string("api-supported-versions", "1.0, 2.0"))
                                .andExpect(header().stringValues(HttpHeaders.LINK,
                                                hasItem(containsString("/api/v2/courses>; rel=\"successor-version\""))))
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
        void v2CourseListingPreservesFiltersInPagingLinks() throws Exception {
                courseService.create(new CreateCourseRequest("PAG-901", "Paging example", 3));
                courseService.create(new CreateCourseRequest("PAG-902", "Paging example", 2));
                courseService.create(new CreateCourseRequest("PAG-903", "Paging example", 1));

                String response = mvc.perform(get("/api/v2/courses")
                                .queryParam("search", "PAG-")
                                .queryParam("orderBy", "maxCapacity")
                                .queryParam("descending", "true")
                                .queryParam("page", "2")
                                .queryParam("pageSize", "1"))
                                .andExpect(status().isOk())
                                .andExpect(header().string("api-supported-versions", "1.0, 2.0"))
                                .andExpect(jsonPath("$.data", hasSize(1)))
                                .andExpect(jsonPath("$.data[0].code").value("PAG-902"))
                                .andExpect(jsonPath("$.meta.totalCount").value(3))
                                .andExpect(jsonPath("$.meta.totalPages").value(3))
                                .andExpect(jsonPath("$.meta.page").value(2))
                                .andExpect(jsonPath("$.meta.pageSize").value(1))
                                .andExpect(jsonPath("$.meta.hasPrevious").value(true))
                                .andExpect(jsonPath("$.meta.hasNext").value(true))
                                .andExpect(jsonPath("$.links", hasSize(3)))
                                .andExpect(jsonPath("$.links[?(@.rel == 'self')].method", hasItem("GET")))
                                .andReturn().getResponse().getContentAsString();

                var links = JsonPath.parse(response);
                List<String> next = links.read("$.links[?(@.rel == 'next')].href");
                List<String> previous = links.read("$.links[?(@.rel == 'prev')].href");
                assertThat(next).hasSize(1);
                assertThat(previous).hasSize(1);
                mvc.perform(get(next.getFirst()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data[0].code").value("PAG-903"))
                                .andExpect(jsonPath("$.meta.page").value(3));
                mvc.perform(get(previous.getFirst()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data[0].code").value("PAG-901"))
                                .andExpect(jsonPath("$.meta.page").value(1));
        }

        @Test
        void studentUpdateAndSoftDeleteKeepTheExistingContract() throws Exception {
                var student = students.saveAndFlush(new Student("TMS-API-STU-001", "Initial name",
                                new BigDecimal("3.25")));
                String path = "/api/students/" + student.getId();
                long version = student.getVersion();
                String update = """
                                {"name":"Updated name","gpa":3.50,"version":%d}
                                """.formatted(version);

                mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(update))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(student.getId()))
                                .andExpect(jsonPath("$.name").value("Updated name"))
                                .andExpect(jsonPath("$.version").value(version + 1));
                mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(update))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.title").value("Concurrent modification"));
                mvc.perform(delete(path)).andExpect(status().isOk());
                students.flush();
                mvc.perform(get("/api/admin/students/deleted"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0].name").value("Updated name"));
        }

        @Test
        void studentAndRegistrarListingsKeepTheirPageAndSliceShapes() throws Exception {
                mvc.perform(get("/api/students"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content", hasSize(5)))
                                .andExpect(jsonPath("$.totalElements").value(5));
                mvc.perform(get("/api/registrar/students"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content", hasSize(5)))
                                .andExpect(jsonPath("$.totalElements").doesNotExist());

                String counts = mvc.perform(get("/api/registrar/courses/enrollment-counts"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$", hasSize(2)))
                                .andReturn().getResponse().getContentAsString();
                mvc.perform(get("/api/registrar/courses/top"))
                                .andExpect(status().isOk())
                                .andExpect(content().string(counts));
        }

        @Test
        void openApiGroupsDocumentTheirOwnRoutes() throws Exception {
                mvc.perform(get("/v3/api-docs/v1"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.paths['/api/v1/courses'].get.deprecated").value(true))
                                .andExpect(jsonPath("$.paths['/api/{version}/courses']").doesNotExist())
                                .andExpect(jsonPath("$.paths['/api/v2/courses']").doesNotExist());

                mvc.perform(get("/v3/api-docs/v2"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.paths['/api/v2/courses'].get").exists())
                                .andExpect(jsonPath("$.paths['/api/v2/enrollments'].post").exists())
                                .andExpect(jsonPath("$.paths['/api/v2/enrollments/{studentId}/schedule'].get").exists())
                                .andExpect(jsonPath("$.paths['/api/v1/courses']").doesNotExist());

                mvc.perform(get("/v3/api-docs/unversioned"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.paths['/api/courses'].get").exists())
                                .andExpect(jsonPath("$.paths['/api/courses/{courseId}/enrollments'].get").exists())
                                .andExpect(jsonPath("$.paths['/api/courses/{courseId}/enrollments/{id}'].get").exists())
                                .andExpect(jsonPath("$.paths['/api/courses/{courseId}/enrollments'].post").doesNotExist())
                                .andExpect(jsonPath("$.paths['/api/{version}/courses']").doesNotExist())
                                .andExpect(jsonPath("$.paths['/api/v1/courses']").doesNotExist())
                                .andExpect(jsonPath("$.paths['/api/v2/courses']").doesNotExist());
        }

        @Test
        void v2TranscriptRequestReturnsLocationOfReportStatus() throws Exception {
                long studentId = students.findAll().getFirst().getId();
                var response = mvc.perform(post("/api/v2/transcripts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"studentId\":%d}".formatted(studentId)))
                                .andExpect(status().isAccepted())
                                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "5"))
                                .andExpect(jsonPath("$.reportId").isNotEmpty())
                                .andReturn().getResponse();

                String reportId = JsonPath.read(response.getContentAsString(), "$.reportId");
                String location = response.getHeader(HttpHeaders.LOCATION);
                assertThat(location).endsWith("/api/v2/transcripts/" + reportId + "/status");

                mvc.perform(get(location))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.reportId").value(reportId))
                                .andExpect(jsonPath("$.studentId").value(studentId));
        }

        @Test
        void v2EnrollmentReturnsLocationOfStudentSchedule() throws Exception {
                var student = students.saveAndFlush(new Student("TMS-API-V2-001", "API Test Student",
                                new BigDecimal("3.50")));
                var course = courseService.create(new CreateCourseRequest("API-902", "API Test Course", 2));
                String location = mvc.perform(postV2Enrollment(student.getId(), course.code()))
                                .andExpect(status().isCreated())
                                .andExpect(header().string(HttpHeaders.LOCATION,
                                                "http://localhost/api/v2/enrollments/" + student.getId() + "/schedule"))
                                .andExpect(jsonPath("$.enrollmentId").isNumber())
                                .andExpect(jsonPath("$.studentId").value(student.getId()))
                                .andExpect(jsonPath("$.courseCode").value(course.code()))
                                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

                mvc.perform(get(location))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.studentId").value(student.getId()))
                                .andExpect(jsonPath("$.courses", hasSize(1)))
                                .andExpect(jsonPath("$.courses[0].courseCode").value(course.code()))
                                .andExpect(jsonPath("$.courses[0].title").value(course.title()));
        }

        @Test
        void invalidV2EnrollmentReturnsFieldErrors() throws Exception {
                mvc.perform(post("/api/v2/enrollments").contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"studentId":0,"courseCode":"invalid"}
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.title").value("Validation failed"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail").value("One or more fields are invalid."))
                                .andExpect(jsonPath("$.errors.studentId", hasSize(1)))
                                .andExpect(jsonPath("$.errors.courseCode", hasSize(1)));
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
        void v2EnrollmentSupportsCourseReadsAndEnforcesCapacity() throws Exception {
                var course = courseService.create(new CreateCourseRequest("TST-999", "One seat", 1));
                var studentList = students.findAll();
                long studentId = studentList.get(0).getId();
                String collection = "/api/courses/" + course.id() + "/enrollments";
                mvc.perform(post(collection).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"studentId\":%d}".formatted(studentId)))
                                .andExpect(status().isMethodNotAllowed());

                String response = mvc.perform(postV2Enrollment(studentId, course.code()))
                                .andExpect(status().isCreated())
                                .andReturn().getResponse().getContentAsString();
                Number enrollmentId = JsonPath.read(response, "$.enrollmentId");
                mvc.perform(get(collection + "/" + enrollmentId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.courseId").value(course.id()))
                                .andExpect(jsonPath("$.studentId").value(studentId));
                mvc.perform(get(collection))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$", hasSize(1)))
                                .andExpect(jsonPath("$[0].id").value(enrollmentId));
                mvc.perform(postV2Enrollment(studentId, course.code()))
                                .andExpect(status().isConflict())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value("https://tms.local/errors/already_enrolled"));
                mvc.perform(postV2Enrollment(studentList.get(1).getId(), course.code()))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.type").value("https://tms.local/errors/course_full"));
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
                        long enrollmentId = createEnrollment(student.getId(), course.code()).enrollmentId();

                        assertThat(enrollmentId).isPositive();
                        var reloaded = enrollmentService.get(course.id(), enrollmentId);
                        assertThat(reloaded.id()).isEqualTo(enrollmentId);
                        assertThat(reloaded.courseId()).isEqualTo(course.id());
                        assertThat(reloaded.studentId()).isEqualTo(student.getId());
                        assertThat(reloaded.enrolledAt()).isNotNull();
                        assertThat(enrollmentService.listByCourse(course.id()))
                                        .extracting(EnrollmentResponse::id).containsExactly(enrollmentId);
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
                var first = createEnrollment(studentList.get(0).getId(), enrolledCourse.code());
                var second = createEnrollment(studentList.get(1).getId(), enrolledCourse.code());

                assertThat(enrollmentService.listByCourse(enrolledCourse.id()))
                                .extracting(EnrollmentResponse::id)
                                .containsExactly(first.enrollmentId(), second.enrollmentId());
                assertThat(enrollmentService.listByCourse(emptyCourse.id())).isEmpty();
                mvc.perform(get("/api/courses/{courseId}/enrollments/{id}", emptyCourse.id(), first.enrollmentId()))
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
                                .andExpect(jsonPath("$.title").value("Course not found"))
                                .andExpect(jsonPath("$.detail").value("No course with id %d.".formatted(missing)));
                mvc.perform(get("/api/courses/" + course.id() + "/enrollments/" + missing))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.title").value("Enrollment not found"))
                                .andExpect(jsonPath("$.detail").value(
                                                "Course %d has no enrollment %d.".formatted(course.id(), missing)));
                mvc.perform(postV2Enrollment(missing, course.code()))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.type").value("https://tms.local/errors/student_not_found"));
                mvc.perform(postV2Enrollment(students.findAll().getFirst().getId(), "MIS-999"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.type").value("https://tms.local/errors/course_not_found"));
        }

        @Test
        void capacityCannotBeReducedBelowEnrollment() throws Exception {
                var course = courseService.create(new CreateCourseRequest("TST-999", "Two seats", 2));
                var studentList = students.findAll();
                createEnrollment(studentList.get(0).getId(), course.code());
                createEnrollment(studentList.get(1).getId(), course.code());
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

        private EnrollmentCreated createEnrollment(long studentId, String courseCode) {
                return enrollStudentHandler.handle(new EnrollStudentCommand(studentId, courseCode))
                                .match(value -> value, error -> {
                                        throw new AssertionError("Enrollment failed: " + error);
                                });
        }

        private static MockHttpServletRequestBuilder postV2Enrollment(long studentId, String courseCode) {
                return post("/api/v2/enrollments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"studentId":%d,"courseCode":"%s"}
                                                """.formatted(studentId, courseCode));
        }
}
