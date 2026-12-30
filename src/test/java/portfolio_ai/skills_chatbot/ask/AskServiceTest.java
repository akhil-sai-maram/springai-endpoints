package portfolio_ai.skills_chatbot.ask;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.session.SessionService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import portfolio_ai.skills_chatbot.portfolio.PortfolioContentService;

import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.eq;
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
    private SessionService sessionService;

    private AskService askService;

    @BeforeEach
    void setUp() {
        chatClientBuilder = mock(ChatClient.Builder.class);
        chatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        callResponseSpec = mock(ChatClient.CallResponseSpec.class);
        portfolioContentService = mock(PortfolioContentService.class);
        systemPromptResource = new ByteArrayResource("You are an assistant. Context: {Context}".getBytes());
        sessionService = mock(SessionService.class);

        when(chatClientBuilder.defaultAdvisors(anyList())).thenReturn(chatClientBuilder);
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(String.class))).thenReturn(requestSpec);
        when(requestSpec.advisors(any(Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);

        askService = new AskService(chatClientBuilder, portfolioContentService, systemPromptResource, sessionService);
    }

    @Test
    void askUsesGroundedSystemPromptRenderedFromTemplateWhenContextIsPresent() {
        when(portfolioContentService.getContext()).thenReturn("Akhil's background.");
        when(callResponseSpec.content()).thenReturn("Akhil has backend engineering experience.");

        String result = askService.ask("What is Akhil's experience?", "conv-1");

        assertThat(result).isEqualTo("Akhil has backend engineering experience.");
        verify(requestSpec).system("You are an assistant. Context: Akhil's background.");
        verify(requestSpec).user("What is Akhil's experience?");
    }

    @Test
    void askFallsBackToGenericSystemPromptWhenContextIsEmpty() {
        when(portfolioContentService.getContext()).thenReturn("");
        when(callResponseSpec.content()).thenReturn("I can help with general questions.");

        askService.ask("What is Akhil's experience?", "conv-1");

        verify(requestSpec).system("You are a helpful assistant.");
    }

    @Test
    void askFallsBackToGenericSystemPromptWhenContextIsWhitespaceOnly() {
        when(portfolioContentService.getContext()).thenReturn("   ");
        when(callResponseSpec.content()).thenReturn("I can help with general questions.");

        askService.ask("What is Akhil's experience?", "conv-1");

        verify(requestSpec).system("You are a helpful assistant.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void askScopesTheCallToTheGivenConversationId() {
        when(portfolioContentService.getContext()).thenReturn("context");
        when(callResponseSpec.content()).thenReturn("answer");

        askService.ask("What is Akhil's experience?", "conv-42");

        ArgumentCaptor<Consumer<ChatClient.AdvisorSpec>> captor = ArgumentCaptor.forClass(Consumer.class);
        verify(requestSpec).advisors(captor.capture());

        ChatClient.AdvisorSpec advisorSpec = mock(ChatClient.AdvisorSpec.class);
        when(advisorSpec.param(anyString(), any())).thenReturn(advisorSpec);
        captor.getValue().accept(advisorSpec);

        verify(advisorSpec).param(anyString(), eq("conv-42"));
    }
}
