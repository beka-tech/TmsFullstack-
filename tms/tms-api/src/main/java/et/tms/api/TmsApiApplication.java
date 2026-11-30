package et.tms.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "et.tms")
@ConfigurationPropertiesScan
@EntityScan(basePackages = "et.tms.domain")
@EnableJpaRepositories(basePackages = "et.tms.infrastructure.persistence")
public class TmsApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TmsApiApplication.class, args);
    }
}
