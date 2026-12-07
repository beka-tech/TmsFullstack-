package et.tms.infrastructure.repository;

import et.tms.application.course.enrollment.EnrollmentResponse;
import et.tms.application.enrollment.schedule.ScheduleItemDto;
import et.tms.domain.entity.Enrollment;
import et.tms.application.report.CourseAverageGpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository
                extends JpaRepository<Enrollment, Long>, JpaSpecificationExecutor<Enrollment> {
        @Query("""
                        select new et.tms.application.report.CourseAverageGpa(c.title, avg(s.gpa))
                         from Enrollment e join e.course c join e.student s
                         group by c.title

                        """)
        List<CourseAverageGpa> averageGpaPerCourse();

        boolean existsByCourseIdAndStudentId(Long courseId, Long studentId);

        long countByCourseId(Long courseId);

        @Query("""
                        SELECT new et.tms.application.course.enrollment.EnrollmentResponse( e.id, e.course.id,e.student.id,e.enrolledAt)
                                                From Enrollment e
                                                            WHERE e.course.id =:courseId and e.id =:id
                        """)
        Optional<EnrollmentResponse> findResponse(
                        @Param("courseId") Long courseId,
                        @Param("id") Long id);

        // Fetch enrollment data for a course, directly into the response DTO.
        @Query("""
                        SELECT new et.tms.application.course.enrollment.EnrollmentResponse(
                            e.id,
                            e.course.id,
                            e.student.id,
                            e.enrolledAt
                        )
                        FROM Enrollment e
                        WHERE e.course.id = :courseId
                        ORDER BY e.id
                        """)
        List<EnrollmentResponse> findResponsesByCourse(@Param("courseId") Long courseId);

        @Query("""
                        select new et.tms.application.enrollment.schedule.ScheduleItemDto(
                        c.code, c.title)
                        from Enrollment e join e.course c
                        where e.student.id = :studentId
                        order by c.code""")
        List<ScheduleItemDto> findSchedule(@Param("studentId") Long studentId);

        boolean existsByCourseIdAndStudentId(
                        long courseId,
                        long studentId);

}
