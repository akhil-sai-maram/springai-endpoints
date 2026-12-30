package portfolio_ai.skills_chatbot.portfolio;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PortfolioContentFetcherTest {

    private MockRestServiceServer mockServer;
    private PortfolioContentFetcher fetcher;
    private ListAppender<ILoggingEvent> logAppender;

    private static final PortfolioProperties PROPERTIES = new PortfolioProperties(
            "https://example.com/cv.pdf",
            new PortfolioProperties.GitHub("test-owner", "test-repo", "main", "test-token")
    );

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        fetcher = new PortfolioContentFetcher(builder, PROPERTIES);

        logAppender = new ListAppender<>();
        logAppender.start();
        ((Logger) LoggerFactory.getLogger(PortfolioContentFetcher.class)).addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        ((Logger) LoggerFactory.getLogger(PortfolioContentFetcher.class)).detachAppender(logAppender);
    }

    @Test
    void fetchResumePdfReturnsBytesFromConfiguredUrl() {
        byte[] pdfBytes = "fake-pdf-bytes".getBytes();
        mockServer.expect(requestTo("https://example.com/cv.pdf"))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andRespond(withSuccess(pdfBytes, MediaType.APPLICATION_PDF));

        byte[] result = fetcher.fetchResumePdf();

        assertThat(result).isEqualTo(pdfBytes);
        mockServer.verify();
    }

    @Test
    void fetchResumePdfWrapsNon2xxResponseInPortfolioContentFetchException() {
        mockServer.expect(requestTo("https://example.com/cv.pdf"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> fetcher.fetchResumePdf())
                .isInstanceOf(PortfolioContentFetchException.class);
    }

    @Test
    void fetchJsonResourceRequestsCorrectGithubUrlWithAuthHeaders() {
        mockServer.expect(requestTo(
                        "https://api.github.com/repos/test-owner/test-repo/contents/src/resources/experience_data.json?ref=main"))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andExpect(header("X-GitHub-Api-Version", "2022-11-28"))
                .andRespond(withSuccess("{\"work_experience\":[]}", MediaType.APPLICATION_JSON));

        String result = fetcher.fetchJsonResource("experience_data.json");

        assertThat(result).isEqualTo("{\"work_experience\":[]}");
        mockServer.verify();
    }

    @Test
    void fetchJsonResourceWrapsNon2xxResponseInPortfolioContentFetchException() {
        mockServer.expect(requestTo(
                        "https://api.github.com/repos/test-owner/test-repo/contents/src/resources/experience_data.json?ref=main"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> fetcher.fetchJsonResource("experience_data.json"))
                .isInstanceOf(PortfolioContentFetchException.class);
    }

    @Test
    void fetchJsonResourceLogsErrorMentioningGithubTokenOn401() {
        mockServer.expect(requestTo(
                        "https://api.github.com/repos/test-owner/test-repo/contents/src/resources/experience_data.json?ref=main"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> fetcher.fetchJsonResource("experience_data.json"))
                .isInstanceOf(PortfolioContentFetchException.class);

        assertThat(logAppender.list)
                .anySatisfy(event -> {
                    assertThat(event.getLevel()).isEqualTo(Level.ERROR);
                    assertThat(event.getFormattedMessage()).contains("GITHUB_TOKEN");
                });
    }

    @Test
    void fetchJsonResourceLogsErrorMentioningGithubTokenOn403() {
        mockServer.expect(requestTo(
                        "https://api.github.com/repos/test-owner/test-repo/contents/src/resources/experience_data.json?ref=main"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> fetcher.fetchJsonResource("experience_data.json"))
                .isInstanceOf(PortfolioContentFetchException.class);

        assertThat(logAppender.list)
                .anySatisfy(event -> {
                    assertThat(event.getLevel()).isEqualTo(Level.ERROR);
                    assertThat(event.getFormattedMessage()).contains("GITHUB_TOKEN");
                });
    }
}
