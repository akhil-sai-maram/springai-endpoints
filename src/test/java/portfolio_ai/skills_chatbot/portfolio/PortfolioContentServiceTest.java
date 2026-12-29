package portfolio_ai.skills_chatbot.portfolio;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PortfolioContentServiceTest {

    @Test
    void getContextReturnsEmptyStringBeforeRunHasExecuted() {
        PortfolioContentFetcher fetcher = mock(PortfolioContentFetcher.class);
        PdfTextExtractor extractor = mock(PdfTextExtractor.class);
        PortfolioContentService service = new PortfolioContentService(fetcher, extractor);

        assertThat(service.getContext()).isEmpty();
    }

    @Test
    void runCombinesAllSourcesIntoContextWhenAllFetchesSucceed() {
        PortfolioContentFetcher fetcher = mock(PortfolioContentFetcher.class);
        PdfTextExtractor extractor = mock(PdfTextExtractor.class);
        when(fetcher.fetchResumePdf()).thenReturn(new byte[0]);
        when(extractor.extractText(new byte[0])).thenReturn("resume text");
        when(fetcher.fetchJsonResource("experience_data.json")).thenReturn("experience json");
        when(fetcher.fetchJsonResource("education_data.json")).thenReturn("education json");
        when(fetcher.fetchJsonResource("certifications_data.json")).thenReturn("certifications json");
        when(fetcher.fetchJsonResource("project_data.json")).thenReturn("project json");
        PortfolioContentService service = new PortfolioContentService(fetcher, extractor);

        service.run(new DefaultApplicationArguments());

        String context = service.getContext();
        assertThat(context).contains("resume text");
        assertThat(context).contains("experience json");
        assertThat(context).contains("education json");
        assertThat(context).contains("certifications json");
        assertThat(context).contains("project json");
    }

    @Test
    void runSkipsFailedSourceWithoutPreventingOthersFromBeingIncluded() {
        PortfolioContentFetcher fetcher = mock(PortfolioContentFetcher.class);
        PdfTextExtractor extractor = mock(PdfTextExtractor.class);
        when(fetcher.fetchResumePdf()).thenThrow(new PortfolioContentFetchException("boom", new RuntimeException()));
        when(fetcher.fetchJsonResource("experience_data.json")).thenReturn("experience json");
        when(fetcher.fetchJsonResource("education_data.json")).thenReturn("education json");
        when(fetcher.fetchJsonResource("certifications_data.json")).thenReturn("certifications json");
        when(fetcher.fetchJsonResource("project_data.json")).thenReturn("project json");
        PortfolioContentService service = new PortfolioContentService(fetcher, extractor);

        service.run(new DefaultApplicationArguments());

        String context = service.getContext();
        assertThat(context).doesNotContain("resume");
        assertThat(context).contains("experience json");
    }

    @Test
    void runResultsInEmptyContextWhenEverySourceFails() {
        PortfolioContentFetcher fetcher = mock(PortfolioContentFetcher.class);
        PdfTextExtractor extractor = mock(PdfTextExtractor.class);
        when(fetcher.fetchResumePdf()).thenThrow(new PortfolioContentFetchException("boom", new RuntimeException()));
        when(fetcher.fetchJsonResource(anyString())).thenThrow(new PortfolioContentFetchException("boom", new RuntimeException()));
        PortfolioContentService service = new PortfolioContentService(fetcher, extractor);

        service.run(new DefaultApplicationArguments());

        assertThat(service.getContext()).isEmpty();
    }
}
