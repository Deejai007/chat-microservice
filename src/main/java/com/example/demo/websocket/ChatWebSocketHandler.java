package com.example.demo.websocket;

import com.example.demo.dto.ChatMessageDto;
import com.example.demo.model.ChatMessage;
import com.example.demo.service.ChatService;
import com.example.demo.service.SessionManager;
import com.example.demo.util.WebSocketUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    private final ChatService chatService;
    private final SessionManager sessionManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ChatWebSocketHandler(ChatService chatService, SessionManager sessionManager) {
        this.chatService = chatService;
        this.sessionManager = sessionManager;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String userId = WebSocketUtils.extractUserId(session);
        if (userId != null && !userId.isEmpty()) {
            session.getAttributes().put("userId", userId); // for reverse lookup on message/close
            sessionManager.register(userId, session);
            logger.info("Connection established. sessionId={}, userId={}, remote={}", session.getId(), userId, session.getRemoteAddress());
        } else {
            logger.warn("Connection rejected (missing userId). sessionId={}, remote={}", session.getId(), session.getRemoteAddress());
            try {
                session.close(CloseStatus.POLICY_VIOLATION);
            } catch (IOException e) {
                logger.error("Failed to close rejected session {}: {}", session.getId(), e.getMessage(), e);
            }
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String userId = (String) session.getAttributes().get("userId");
        if (userId == null) {
            logger.debug("Received message for unknown session: sessionId={}", session.getId());
            return;
        }

        String payload = message.getPayload();
        if (payload == null || payload.trim().isEmpty() || "undefined".equals(payload.trim())) {
            logger.warn("Received invalid or empty payload from userId={} sessionId={}: '{}'", userId, session.getId(), payload);
            return;
        }

        logger.debug("Received message payload from userId={} sessionId={}: {}", userId, session.getId(), payload);

        ChatMessageDto dto;
        try {
            dto = objectMapper.readValue(payload, ChatMessageDto.class);
        } catch (Exception e) {
            logger.error("Failed to parse message payload from userId={} sessionId={}: '{}'", userId, session.getId(), payload, e);
            return;
        }

        if (dto.getContent() == null || dto.getContent().trim().isEmpty()) {
            logger.warn("Received empty message from userId={}, ignoring.", userId);
            return;
        }

        ChatMessage chatMsg = new ChatMessage(userId, dto.getReceiver(), dto.getContent(), dto.getMessageType());

        if (chatMsg.getReceiver() != null && !chatMsg.getReceiver().isEmpty()) {
            logger.info("Routing private message from {} to {}: {}", userId, chatMsg.getReceiver(), chatMsg.getContent());
            try {
                chatService.sendPrivateMessage(chatMsg);
                logger.debug("Private message sent from {} to {}", userId, chatMsg.getReceiver());
            } catch (Exception e) {
                logger.error("Failed to send private message from {} to {}: {}", userId, chatMsg.getReceiver(), e.getMessage(), e);
                // don't close sender session; keep websocket alive
            }
        } else {
            logger.info("Broadcasting message from {} to all: {}", userId, chatMsg.getContent());
            try {
                chatService.broadcastMessage(chatMsg);
                logger.debug("Broadcast complete for message from {}", userId);
            } catch (Exception e) {
                logger.error("Failed to broadcast message from {}: {}", userId, e.getMessage(), e);
                // keep sender connection alive
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String userId = (String) session.getAttributes().get("userId");
        if (userId != null) {
            sessionManager.unregister(userId);
            logger.info("Connection closed. sessionId={}, userId={}, status={}", session.getId(), userId, status);
        } else {
            logger.info("Connection closed for unknown session. sessionId={}, status={}", session.getId(), status);
        }
    }
}
