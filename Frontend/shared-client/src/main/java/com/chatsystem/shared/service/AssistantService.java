package com.chatsystem.shared.service;

import com.chatsystem.shared.validation.ValidationResult;

/** Draft assistance invoked explicitly by the user. */
public interface AssistantService {
    ValidationResult<String> reply(long conversationId, String prompt);
    ValidationResult<String> suggest(String mode, String text);
}
