package et.tms.api.web;

import java.util.regex.Pattern;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private static final Pattern VERSIONED =
            Pattern.compile("/api/v\\d+(/.*)?");

    private final AuditLogInterceptor auditLog;

    public WebConfig(AuditLogInterceptor auditLog) {
        this.auditLog = auditLog;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(auditLog)
                .addPathPatterns("/api/**");
    }

    @Override
    public void configureApiVersioning(ApiVersionConfigurer configurer) {
        configurer
                .usePathSegment(1, path -> VERSIONED.matcher(
                        path.pathWithinApplication().value()).matches())
                .setVersionRequired(false)
                .addSupportedVersions("1.0", "2.0");
    }
}