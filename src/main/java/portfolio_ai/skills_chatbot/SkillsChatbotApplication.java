package portfolio_ai.skills_chatbot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SkillsChatbotApplication {

	public static void main(String[] args) {
		SpringApplication.run(SkillsChatbotApplication.class, args);
	}

}
