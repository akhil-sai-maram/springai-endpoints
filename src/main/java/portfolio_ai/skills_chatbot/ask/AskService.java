package portfolio_ai.skills_chatbot.ask;

import org.springframework.ai.chat.client.ChatClient;
import portfolio_ai.skills_chatbot.portfolio.PortfolioContentService;
import org.springframework.stereotype.Service;

@Service
public class AskService {

    private static final String FALLBACK_SYSTEM_PROMPT = "You are a helpful assistant.";

    private final ChatClient chatClient;
    private final PortfolioContentService portfolioContentService;

    public AskService(ChatClient.Builder chatClientBuilder, PortfolioContentService portfolioContentService) {
        this.chatClient = chatClientBuilder.build();
        this.portfolioContentService = portfolioContentService;
    }

    public String ask(String question) {
        return chatClient.prompt()
                .system(buildSystemPrompt())
                .user(question)
                .call()
                .content();
    }

    private String buildSystemPrompt() {
        String context = portfolioContentService.getContext();
        if (context.isBlank()) {
            return FALLBACK_SYSTEM_PROMPT;
        }
        return "You are an assistant answering questions about Akhil Maram's professional background. "
                + "Use the following information:\n" + context;
    }
}
