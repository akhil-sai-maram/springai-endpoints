package portfolio_ai.skills_chatbot.portfolio;

/**
 * Raised when a portfolio content source (PDF or JSON resource file) cannot be fetched.
 * Always caught by {@link PortfolioContentService} — never propagates to application startup.
 */
public class PortfolioContentFetchException extends RuntimeException {
    public PortfolioContentFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
