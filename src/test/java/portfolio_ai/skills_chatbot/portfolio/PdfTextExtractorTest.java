package portfolio_ai.skills_chatbot.portfolio;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.file.Files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextExtractorTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    void extractTextReturnsKnownContentFromSamplePdf() throws IOException {
        byte[] pdfBytes = Files.readAllBytes(new ClassPathResource("sample-resume.pdf").getFile().toPath());

        String text = extractor.extractText(pdfBytes);

        assertThat(text).contains("Sample Resume Content");
    }

    @Test
    void extractTextWrapsCorruptBytesInPortfolioContentFetchException() {
        byte[] notAPdf = "this is not a pdf".getBytes();

        assertThatThrownBy(() -> extractor.extractText(notAPdf))
                .isInstanceOf(PortfolioContentFetchException.class);
    }
}
