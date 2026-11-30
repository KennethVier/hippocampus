package com.hippocampus.ai.evaluation;

import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

/** Owner-authorized P7-09 test candidate only; never changes production provider configuration. */
final class P709QualificationCandidate {
    static final String MODEL = "gemini-3.6-flash";
    private P709QualificationCandidate() {}

    static HttpOptions httpOptions() {
        return HttpOptions.builder().retryOptions(HttpRetryOptions.builder().attempts(1).build()).build();
    }

    static ChatModel recordingModel(ChatModel delegate) {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                var attempt = P709QualificationEvidence.activeAttempt();
                ChatResponse response = delegate.call(prompt);
                attempt.response(response);
                return response;
            }
        };
    }
}
