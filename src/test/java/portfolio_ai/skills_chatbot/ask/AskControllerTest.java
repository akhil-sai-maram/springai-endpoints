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
        given(askService.ask("What is Akhil's experience?"))
                .willReturn("Akhil has experience in backend engineering.");

        mvc.perform(post("/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is Akhil's experience?\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string("Akhil has experience in backend engineering."));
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
