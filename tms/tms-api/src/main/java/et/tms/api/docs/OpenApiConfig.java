package et.tms.api.docs;

import io.swagger.v3.oas.models.Paths;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    GroupedOpenApi v1() {
        return group(
                "v1",
                "1.0",
                "API Version 1.0 (Deprecated)",
                "et.tms.api.course.v1"
        );
    }

    @Bean
    GroupedOpenApi v2() {
        return group(
                "v2",
                "2.0",
                "API Version 2.0",
                "et.tms.api.course.v2",
                "et.tms.api.enrollment.v2"
        );
    }

    @Bean
    GroupedOpenApi unversioned() {
        return GroupedOpenApi.builder()
                .group("unversioned")
                .displayName("Legacy API")
                .packagesToScan("et.tms.api.course")
                .pathsToMatch("/api/courses", "/api/courses/**")
                .build();
    }

    private static GroupedOpenApi group(
            String name,
            String mappingVersion,
            String title,
            String... controllerPackages) {

        return GroupedOpenApi.builder()
                .group(name)
                .displayName(title)
                .packagesToScan(controllerPackages)
                .addOpenApiCustomizer(substituteVersion(name, mappingVersion))
                .build();
    }

    private static OpenApiCustomizer substituteVersion(
            String version, String mappingVersion) {

        return openApi -> {

            if (openApi.getPaths() == null) {
                return;
            }

            Paths substituted = new Paths();

            openApi.getPaths().forEach((path, item) -> {

                if (item.getParameters() != null) {
                    item.getParameters().removeIf(p ->
                            "version".equals(p.getName())
                            && "path".equals(p.getIn()));
                }

                item.readOperations().forEach(operation -> {

                    if (operation.getParameters() != null) {
                        operation.getParameters().removeIf(p ->
                                "version".equals(p.getName())
                                && "path".equals(p.getIn()));
                    }

                    if ("v1".equals(version)) {
                        operation.setDeprecated(true);
                    }
                });

                // Springdoc may already have substituted the numeric version from the mapping.
                String mappingPrefix = "/api/" + mappingVersion + "/";
                String publicPath = path.startsWith(mappingPrefix)
                        ? "/api/" + version + "/" + path.substring(mappingPrefix.length())
                        : path.replace("{version}", version);
                substituted.addPathItem(publicPath, item);
            });

            openApi.setPaths(substituted);
        };
    }
}