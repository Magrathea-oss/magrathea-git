package works.magrathea.git.bootstrap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(scanBasePackages = "works.magrathea.git")
@ConfigurationPropertiesScan(basePackages = "works.magrathea.git.bootstrap")
public class MagratheaGitApplication {

    public static void main(String[] args) {
        SpringApplication.run(MagratheaGitApplication.class, args);
    }
}
