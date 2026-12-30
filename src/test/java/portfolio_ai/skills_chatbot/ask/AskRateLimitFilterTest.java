package portfolio_ai.skills_chatbot.ask;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AskController.class)
@TestPropertySource(properties = {
        "app.cors.allowed-origin=https://akhil-maram.vercel.app",
        "app.rate-limit.requests-per-minute=2"
})
class AskRateLimitFilterTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AskService askService;

    @Test
    void blocksRequestsExceedingConfiguredLimitForSameClient() throws Exception {
        given(askService.ask(eq("What is Akhil's experience?"), any())).willReturn("An answer.");

        mvc.perform(postAsk()).andExpect(status().isOk());
        mvc.perform(postAsk()).andExpect(status().isOk());
        mvc.perform(postAsk()).andExpect(status().isTooManyRequests());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postAsk() {
        return post("/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is Akhil's experience?\"}");
    }
}
