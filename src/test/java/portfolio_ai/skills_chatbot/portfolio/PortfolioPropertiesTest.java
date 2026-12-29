package portfolio_ai.skills_chatbot.portfolio;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = PortfolioPropertiesTest.TestConfig.class)
@TestPropertySource(properties = {
        "portfolio.resume-pdf-url=https://example.com/cv.pdf",
        "portfolio.github.owner=test-owner",
        "portfolio.github.repo=test-repo",
        "portfolio.github.branch=main",
        "portfolio.github.token=test-token"
})
class PortfolioPropertiesTest {

    @Configuration
    @EnableConfigurationProperties(PortfolioProperties.class)
    static class TestConfig {
    }

    @Autowired
    private PortfolioProperties properties;

    @Test
    void bindsResumePdfUrlAndGithubProperties() {
        assertThat(properties.resumePdfUrl()).isEqualTo("https://example.com/cv.pdf");
        assertThat(properties.github().owner()).isEqualTo("test-owner");
        assertThat(properties.github().repo()).isEqualTo("test-repo");
        assertThat(properties.github().branch()).isEqualTo("main");
        assertThat(properties.github().token()).isEqualTo("test-token");
    }
}
