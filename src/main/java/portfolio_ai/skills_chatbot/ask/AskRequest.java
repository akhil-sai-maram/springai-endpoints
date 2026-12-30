package portfolio_ai.skills_chatbot.ask;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;

public record AskRequest(
        @NonNull
        @NotBlank
        @Size(max = 1000)
        String question,
        String conversationId
) {
}
