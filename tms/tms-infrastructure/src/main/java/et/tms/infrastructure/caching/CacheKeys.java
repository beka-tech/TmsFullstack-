package et.tms.infrastructure.caching;

import et.tms.application.common.PagedRequest;

public final class CacheKeys {
  private CacheKeys() {
  }

  /** Everything about courses lives in one named cache (our "tag"). */
  public static final String COURSES = "courses";
  /** Bump when CourseResponse changes shape; old keys stop matching. */
  private static final String SCHEMA_VERSION = "v2";

  public static String course(String code) {
    return SCHEMA_VERSION + ":course:" + code;
  }

  public static String page(PagedRequest r) {
    return "%s:courses:page=%d,size=%d,q=%s,order=%s,desc=%b"
        .formatted(SCHEMA_VERSION, r.page(), r.pageSize(),
            r.search(), r.orderBy(), r.descending());
  }
}