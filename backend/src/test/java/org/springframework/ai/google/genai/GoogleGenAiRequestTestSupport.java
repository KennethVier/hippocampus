package org.springframework.ai.google.genai;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.ai.chat.prompt.Prompt;

/** Exercises SDK request conversion through call(), replacing provider I/O at its test seam. */
public final class GoogleGenAiRequestTestSupport {
    private GoogleGenAiRequestTestSupport() {}

    public static GoogleGenAiChatModel.GeminiRequest request(
            Prompt prompt, GoogleGenAiChatOptions modelDefaults) {
        Client client = mock(Client.class);
        var model = spy(GoogleGenAiChatModel.builder()
                .genAiClient(client)
                .options(modelDefaults)
                .build());
        var captured = new AtomicReference<GoogleGenAiChatModel.GeminiRequest>();
        doAnswer(invocation -> {
            captured.set(invocation.getArgument(0));
            return GenerateContentResponse.builder().modelVersion("offline-fixture")
                    .candidates(List.of()).build();
        }).when(model).getContentResponse(any());
        model.call(prompt);
        verifyNoInteractions(client);
        return Objects.requireNonNull(captured.get(), "SDK did not create an outbound request");
    }
}
