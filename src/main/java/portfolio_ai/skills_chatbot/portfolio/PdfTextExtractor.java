package portfolio_ai.skills_chatbot.portfolio;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class PdfTextExtractor {

    /**
     * Extracts plain text from a PDF's raw bytes.
     *
     * @param pdfBytes the raw PDF file content
     * @return the extracted plain text
     * @throws PortfolioContentFetchException if the PDF cannot be parsed
     */
    public String extractText(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            return new PDFTextStripper().getText(document);
        } catch (IOException e) {
            throw new PortfolioContentFetchException("Failed to extract text from resume PDF", e);
        }
    }
}
