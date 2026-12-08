package com.chatsystem.backend.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AssistantServiceTest {
    @Test void unsolicitedMarkdownAndLineBreaksYieldAChatReadyDraft() {
        assertEquals("Plan Meet at 14:00 Bring C++ & C#",
                AssistantService.chatDraft("## Plan\n- **Meet at 14:00**\r\n- Bring C++ & C#"));
    }

    @Test void literalExamplesAndMeaningfulPunctuationSurvive() {
        assertEquals("Use **bold**, C#, $5 and 2 * 3.",
                AssistantService.chatDraft("Use `**bold**`, C#, $5 and 2 * 3."));
        assertEquals("## literal title", AssistantService.chatDraft("```text\n## literal title\n```"));
    }
}
