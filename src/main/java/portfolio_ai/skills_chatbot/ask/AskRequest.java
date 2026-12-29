package portfolio_ai.skills_chatbot.ask;

import org.jspecify.annotations.NonNull;

public record AskRequest(
        @NonNull
        String question
) {
}
