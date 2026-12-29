package portfolio_ai.skills_chatbot.ask;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AskController.class)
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
}
