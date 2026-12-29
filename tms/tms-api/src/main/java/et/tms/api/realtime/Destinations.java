package et.tms.api.realtime;

/**
 * The one place destination names are spelled. Everything else calls
 * these methods, so a typo is a compile error, not a silent no-show.
 */
public final class Destinations {
  public static final String STUDENT_PREFIX = "/topic/student-";
  public static final String COURSE_PREFIX = "/topic/course-";

  private Destinations() {
  }

  public static String student(long studentId) {
    return STUDENT_PREFIX + studentId;
  }

  public static String course(String courseCode) {
    return COURSE_PREFIX + courseCode;
  }
}