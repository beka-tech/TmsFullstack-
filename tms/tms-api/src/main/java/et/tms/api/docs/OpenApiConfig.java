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
                "API Version 1.0 (Deprecated)",
                "et.tms.api.controller.v1"
        );
    }

    @Bean
    GroupedOpenApi v2() {
        return group(
                "v2",
                "API Version 2.0",
                "et.tms.api.controller.v2"
        );
    }

    @Bean
    GroupedOpenApi unversioned() {
        return GroupedOpenApi.builder()
                .group("unversioned")
                .displayName("Legacy API")
                .packagesToScan("et.tms.api.course")
                .build();
    }

    private static GroupedOpenApi group(
            String name,
            String title,
            String controllerPackage) {

        return GroupedOpenApi.builder()
                .group(name)
                .displayName(title)
                .packagesToScan(controllerPackage)
                .addOpenApiCustomizer(substituteVersion(name))
                .build();
    }

    private static OpenApiCustomizer substituteVersion(
            String version) {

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

                substituted.addPathItem(
                        path.replace("{version}", version),
                        item
                );
            });

            openApi.setPaths(substituted);
        };
    }
}