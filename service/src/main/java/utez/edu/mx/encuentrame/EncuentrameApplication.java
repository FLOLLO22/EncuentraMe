package utez.edu.mx.encuentrame;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EncuentrameApplication {
    public static void main(String[] args) {
        SpringApplication.run(EncuentrameApplication.class, args);
    }
}
