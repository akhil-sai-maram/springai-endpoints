package portfolio_ai.skills_chatbot.ask;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import portfolio_ai.skills_chatbot.portfolio.PortfolioContentService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AskServiceTest {

    private ChatClient.Builder chatClientBuilder;
    private ChatClient chatClient;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec callResponseSpec;
    private PortfolioContentService portfolioContentService;
    private Resource systemPromptResource;

    private AskService askService;

    @BeforeEach
    void setUp() {
        chatClientBuilder = mock(ChatClient.Builder.class);
        chatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        callResponseSpec = mock(ChatClient.CallResponseSpec.class);
        portfolioContentService = mock(PortfolioContentService.class);
        systemPromptResource = new ByteArrayResource("You are an assistant. Context: {Context}".getBytes());

        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);

        askService = new AskService(chatClientBuilder, portfolioContentService, systemPromptResource);
    }

    @Test
    void askUsesGroundedSystemPromptRenderedFromTemplateWhenContextIsPresent() {
        when(portfolioContentService.getContext()).thenReturn("Akhil's background.");
        when(callResponseSpec.content()).thenReturn("Akhil has backend engineering experience.");

        String result = askService.ask("What is Akhil's experience?");

        assertThat(result).isEqualTo("Akhil has backend engineering experience.");
        verify(requestSpec).system("You are an assistant. Context: Akhil's background.");
        verify(requestSpec).user("What is Akhil's experience?");
    }

    @Test
    void askFallsBackToGenericSystemPromptWhenContextIsEmpty() {
        when(portfolioContentService.getContext()).thenReturn("");
        when(callResponseSpec.content()).thenReturn("I can help with general questions.");

        askService.ask("What is Akhil's experience?");

        verify(requestSpec).system("You are a helpful assistant.");
    }

    @Test
    void askFallsBackToGenericSystemPromptWhenContextIsWhitespaceOnly() {
        when(portfolioContentService.getContext()).thenReturn("   ");
        when(callResponseSpec.content()).thenReturn("I can help with general questions.");

        askService.ask("What is Akhil's experience?");

        verify(requestSpec).system("You are a helpful assistant.");
    }
}
