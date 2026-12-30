package portfolio_ai.skills_chatbot.ask;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AskController.class)
@TestPropertySource(properties = "app.cors.allowed-origin=https://akhil-maram.vercel.app")
class AskControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AskService askService;

    @Test
    void returnsAnswerForQuestion() throws Exception {
        given(askService.ask(eq("What is Akhil's experience?"), any()))
                .willReturn("Akhil has experience in backend engineering.");

        mvc.perform(post("/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is Akhil's experience?\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string("Akhil has experience in backend engineering."));
    }

    @Test
    void generatesAndReturnsConversationIdWhenNotSupplied() throws Exception {
        given(askService.ask(eq("Hi"), any())).willReturn("Hello!");

        mvc.perform(post("/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Hi\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Conversation-Id"));
    }

    @Test
    void echoesBackSuppliedConversationIdAndPassesItToAskService() throws Exception {
        given(askService.ask("Hi again", "conv-123")).willReturn("Hello again!");

        mvc.perform(post("/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Hi again\",\"conversationId\":\"conv-123\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Conversation-Id", "conv-123"));
    }

    @Test
    void allowsConfiguredOriginViaCorsPreflight() throws Exception {
        mvc.perform(options("/ask")
                        .header(HttpHeaders.ORIGIN, "https://akhil-maram.vercel.app")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://akhil-maram.vercel.app"));
    }

    @Test
    void rejectsUnconfiguredOriginViaCorsPreflight() throws Exception {
        mvc.perform(options("/ask")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name()))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsBlankQuestion() throws Exception {
        mvc.perform(post("/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsQuestionLongerThanMaxLength() throws Exception {
        String tooLong = "a".repeat(1001);

        mvc.perform(post("/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
