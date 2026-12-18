package et.tms.api.web;

import et.tms.api.ratelimit.ConcurrencyInterceptor;
import et.tms.api.ratelimit.RateLimitInterceptor;

import java.net.URI;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.accept.StandardApiVersionDeprecationHandler;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
public class WebConfig implements WebMvcConfigurer {

        private static final Pattern VERSIONED = Pattern.compile("/api/v\\d+(/.*)?");

        private final AuditLogInterceptor auditLog;
        private final VersionHeadersInterceptor versionHeaders;
        private final RateLimitInterceptor rateLimit;
        private final ConcurrencyInterceptor concurrency;

        public WebConfig(
                        AuditLogInterceptor auditLog,
                        VersionHeadersInterceptor versionHeaders,
                        RateLimitInterceptor rateLimit,
                        ConcurrencyInterceptor concurrency) {

                this.auditLog = auditLog;
                this.versionHeaders = versionHeaders;
                this.rateLimit = rateLimit;
                this.concurrency = concurrency;
        }

        @Override
        public void addInterceptors(InterceptorRegistry registry) {

                registry.addInterceptor(auditLog)
                                .addPathPatterns("/api/**")
                                .order(0);

                registry.addInterceptor(versionHeaders)
                                .addPathPatterns("/api/**")
                                .order(1);

                registry.addInterceptor(rateLimit)
                                .addPathPatterns("/api/**")
                                .order(2);

                registry.addInterceptor(concurrency)
                                .addPathPatterns("/api/*/transcripts")
                                .order(3);

        }

        @Override
        public void configureApiVersioning(ApiVersionConfigurer configurer) {

                configurer
                                .usePathSegment(1, path -> VERSIONED.matcher(
                                                path.pathWithinApplication().value()).matches())
                                .setVersionRequired(false)
                                .addSupportedVersions("1.0", "2.0")
                                .setDeprecationHandler(deprecations());
        }

        private static StandardApiVersionDeprecationHandler deprecations() {

                StandardApiVersionDeprecationHandler handler = new StandardApiVersionDeprecationHandler();

                handler.configureVersion("1.0")
                                .setDeprecationDate(utc(2026, 12, 3))
                                .setDeprecationLink(URI.create(
                                                "https://tms.local/docs/api-versioning"))
                                .setSunsetDate(utc(2026, 12, 13))
                                .setSunsetLink(URI.create(
                                                "https://tms.local/docs/api-versioning#sunset"));

                return handler;
        }

        private static ZonedDateTime utc(int year, int month, int day) {

                return ZonedDateTime.of(
                                year, month, day,
                                0, 0, 0, 0,
                                ZoneOffset.UTC);
        }
}
