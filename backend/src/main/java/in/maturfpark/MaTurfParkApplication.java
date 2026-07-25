package in.maturfpark;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MaTurfParkApplication {

    public static void main(String[] args) {
        SpringApplication.run(MaTurfParkApplication.class, args);
    }
}
