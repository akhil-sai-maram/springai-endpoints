package portfolio_ai.skills_chatbot.portfolio;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PortfolioContentFetcher {

    private static final String GITHUB_API_VERSION = "2022-11-28";
    private static final MediaType GITHUB_RAW_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.github.raw+json");

    private final RestClient restClient;
    private final PortfolioProperties properties;

    public PortfolioContentFetcher(RestClient.Builder restClientBuilder, PortfolioProperties properties) {
        this.restClient = restClientBuilder.build();
        this.properties = properties;
    }

    /**
     * Fetches the resume PDF from its public, unauthenticated URL.
     *
     * @return the raw PDF bytes
     * @throws PortfolioContentFetchException if the request fails or returns a non-2xx status
     */
    public byte[] fetchResumePdf() {
        try {
            return restClient.get()
                    .uri(properties.resumePdfUrl())
                    .accept(MediaType.APPLICATION_PDF)
                    .retrieve()
                    .body(byte[].class);
        } catch (Exception e) {
            throw new PortfolioContentFetchException("Failed to fetch resume PDF from " + properties.resumePdfUrl(), e);
        }
    }

    /**
     * Fetches one JSON resource file's raw text content from the private GitHub repository.
     *
     * @param filename the file name under {@code src/resources/} in the portfolio-webpage repo (e.g. "experience_data.json")
     * @return the raw JSON text
     * @throws PortfolioContentFetchException if the request fails or returns a non-2xx status
     */
    public String fetchJsonResource(String filename) {
        String uri = String.format(
                "https://api.github.com/repos/%s/%s/contents/src/resources/%s?ref=%s",
                properties.github().owner(),
                properties.github().repo(),
                filename,
                properties.github().branch());
        try {
            return restClient.get()
                    .uri(uri)
                    .accept(GITHUB_RAW_MEDIA_TYPE)
                    .header("Authorization", "Bearer " + properties.github().token())
                    .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            throw new PortfolioContentFetchException("Failed to fetch " + filename + " from GitHub", e);
        }
    }
}
