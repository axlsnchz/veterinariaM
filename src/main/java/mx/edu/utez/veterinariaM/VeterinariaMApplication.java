package mx.edu.utez.veterinariaM;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VeterinariaMApplication {

	public static void main(String[] args) {
		SpringApplication.run(VeterinariaMApplication.class, args);
	}

}
