package portfolio_ai.skills_chatbot.portfolio;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "portfolio")
public record PortfolioProperties(
        String resumePdfUrl,
        GitHub github
) {
    public record GitHub(
            String owner,
            String repo,
            String branch,
            String token
    ) {
    }
}
