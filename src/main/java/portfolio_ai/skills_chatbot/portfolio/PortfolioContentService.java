package portfolio_ai.skills_chatbot.portfolio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class PortfolioContentService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PortfolioContentService.class);

    private static final List<String> JSON_RESOURCE_FILES = List.of(
            "experience_data.json",
            "education_data.json",
            "certifications_data.json",
            "project_data.json"
    );

    private final PortfolioContentFetcher fetcher;
    private final PdfTextExtractor pdfTextExtractor;
    private final AtomicReference<String> cachedContext = new AtomicReference<>("");

    public PortfolioContentService(PortfolioContentFetcher fetcher, PdfTextExtractor pdfTextExtractor) {
        this.fetcher = fetcher;
        this.pdfTextExtractor = pdfTextExtractor;
    }

    @Override
    public void run(ApplicationArguments args) {
        cachedContext.set(buildContext());
    }

    /**
     * Returns the cached, combined portfolio context (resume text + JSON resource data).
     * Returns an empty string if fetching failed entirely or has not yet completed.
     */
    public String getContext() {
        return cachedContext.get();
    }

    private String buildContext() {
        StringBuilder context = new StringBuilder();

        appendSection(context, "Resume", this::fetchResumeText);
        for (String filename : JSON_RESOURCE_FILES) {
            appendSection(context, filename, () -> fetcher.fetchJsonResource(filename));
        }

        return context.toString();
    }

    private String fetchResumeText() {
        return pdfTextExtractor.extractText(fetcher.fetchResumePdf());
    }

    private void appendSection(StringBuilder context, String label, java.util.function.Supplier<String> fetch) {
        try {
            String content = fetch.get();
            context.append("=== ").append(label).append(" ===\n");
            context.append(content).append("\n\n");
        } catch (PortfolioContentFetchException e) {
            log.warn("Skipping portfolio content section '{}': {}", label, e.getMessage());
        }
    }
}
