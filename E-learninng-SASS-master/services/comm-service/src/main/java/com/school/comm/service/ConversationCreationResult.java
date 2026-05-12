package com.school.comm.service;

import com.school.comm.api.ConversationResponse;

public record ConversationCreationResult(ConversationResponse response, boolean created) {
}
