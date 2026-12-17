package et.tms.infrastructure.caching;

import et.tms.application.common.NotFoundException;
import et.tms.application.common.PagedRequest;
import et.tms.application.common.PagedResponse;
import et.tms.application.course.CourseResponse;
import et.tms.application.course.port.CachedCourses;
import et.tms.application.enrollment.port.CourseCatalog;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

@Component
public class CaffeineCachedCourses implements CachedCourses {
  private static final Logger log = LoggerFactory.getLogger(CaffeineCachedCourses.class);
  private final Cache cache;
  private final CourseCatalog catalog;
  private final CacheMetrics metrics;

  public CaffeineCachedCourses(CacheManager caches,
      CourseCatalog catalog,
      CacheMetrics metrics) {
    this.cache = caches.getCache(CacheKeys.COURSES);
    this.catalog = catalog;
    this.metrics = metrics;
  }

  @Override
  public CourseResponse byCode(String code) {
    return load(CacheKeys.course(code), () -> catalog.findByCode(code)
        .orElseThrow(() -> new NotFoundException(
            "Course not found",
            "No course with code '%s'.".formatted(code))));
  }

  @Override
  public PagedResponse<CourseResponse> page(PagedRequest request) {
    return load(CacheKeys.page(request),
        () -> catalog.search(request));
  }

  @Override
  public void invalidate() {
    log.info("Invalidating cache {}", CacheKeys.COURSES);
    cache.clear();
  }

  private <T> T load(String key, Callable<T> loader) {

    // prevent concurent cache request
    AtomicBoolean loaded = new AtomicBoolean();
    T value;
    try {
      // One caller runs the loader; concurrent callers for the
      // same key wait for its result instead of querying again.
      value = cache.get(key, () -> {
        loaded.set(true);
        log.info("Cache MISS for {} - fetching from DB", key);
        return loader.call();
      });
    } catch (Cache.ValueRetrievalException e) {
      if (e.getCause() instanceof RuntimeException rethrow) {
        throw rethrow; // NotFoundException etc.
      }
      throw e;
    }
    if (loaded.get()) {
      metrics.miss();
    } else {
      log.info("Cache HIT for {}", key);
      metrics.hit();
    }
    return value;
  }
}