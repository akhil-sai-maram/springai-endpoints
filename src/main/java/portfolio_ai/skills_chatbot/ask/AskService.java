package portfolio_ai.skills_chatbot.ask;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import portfolio_ai.skills_chatbot.portfolio.PortfolioContentService;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AskService {

    private static final String FALLBACK_SYSTEM_PROMPT = "You are a helpful assistant.";

    private final ChatClient chatClient;
    private final PortfolioContentService portfolioContentService;
    private final Resource systemPromptResource;

    public AskService(
            ChatClient.Builder chatClientBuilder,
            PortfolioContentService portfolioContentService,
            @Value("classpath:/prompts/system.st") Resource systemPromptResource) {
        this.chatClient = chatClientBuilder.build();
        this.portfolioContentService = portfolioContentService;
        this.systemPromptResource = systemPromptResource;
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
        return new SystemPromptTemplate(systemPromptResource).render(Map.of("Context", context));
    }
}
