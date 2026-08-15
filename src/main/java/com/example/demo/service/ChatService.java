package com.example.demo.service;

import com.example.demo.model.ChatMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ChatService {

    private static final Logger logger = LoggerFactory.getLogger(ChatService.class);

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final SessionManager sessionManager;
    private final Map<String, Set<String>> chatRooms = new ConcurrentHashMap<>();

    public ChatService(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    public void joinChatRoom(String chatRoomId, String userId) {
        chatRooms.computeIfAbsent(chatRoomId, k -> ConcurrentHashMap.newKeySet()).add(userId);
        logger.info("User {} joined chatRoom {}", userId, chatRoomId);
        logContainers();
    }

    public void leaveChatRoom(String chatRoomId, String userId) {
        Set<String> users = chatRooms.get(chatRoomId);
        if (users != null) {
            users.remove(userId);
            if (users.isEmpty()) {
                chatRooms.remove(chatRoomId);
            }
        }
        logger.info("User {} left chatRoom {}", userId, chatRoomId);
        logContainers();
    }

    public void sendPrivateMessage(ChatMessage message) {
        String receiver = message.getReceiver();
        WebSocketSession session = sessionManager.getSession(receiver).orElse(null);
        if (session != null && session.isOpen()) {
            try {
                String payload = objectMapper.writeValueAsString(message);
                logger.debug("Sending private message to {} payload={}", receiver, payload);
                session.sendMessage(new TextMessage(payload));
                logger.info("Private message delivered to {}", receiver);
            } catch (Exception e) {
                logger.error("Failed to send private message to {}: {}", receiver, e.getMessage(), e);
                // Don't rethrow — keep sender connection alive
            }
        } else {
            logger.warn("Cannot deliver private message to {} - session not available or closed", receiver);
        }
    }

    public void broadcastMessage(ChatMessage message) {
        int sent = 0;
        for (WebSocketSession session : sessionManager.getActiveSessions()) {
            if (session.isOpen()) {
                try {
                    session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
                    sent++;
                } catch (Exception e) {
                    logger.error("Failed to broadcast to session {}: {}", session.getId(), e.getMessage());
                }
            }
        }
        logger.info("Broadcasted message from {} to {} sessions", message.getSender(), sent);
    }

    public void broadcastMessage(ChatMessage message, String excludeUserId) {
        for (Map.Entry<String, WebSocketSession> entry : sessionManager.getSessionMap().entrySet()) {
            if (!entry.getKey().equals(excludeUserId) && entry.getValue().isOpen()) {
                try {
                    entry.getValue().sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
                } catch (Exception e) {
                    logger.error("Failed to send to session {}: {}", entry.getValue().getId(), e.getMessage());
                }
            }
        }
    }

    public void broadcastToChatRoom(String chatRoomId, ChatMessage message) {
        Set<String> users = chatRooms.get(chatRoomId);
        if (users == null) {
            logger.debug("No users in chatRoom {} to broadcast", chatRoomId);
            return;
        }
        int sent = 0;
        for (String userId : users) {
            WebSocketSession session = sessionManager.getSession(userId).orElse(null);
            if (session != null && session.isOpen()) {
                try {
                    session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
                    sent++;
                } catch (Exception e) {
                    logger.error("Failed to send to user {} in room {}: {}", userId, chatRoomId, e.getMessage());
                }
            }
        }
        logger.info("Broadcasted message to chatRoom {}: {} deliveries", chatRoomId, sent);
    }

    private void logContainers() {
        logger.debug("=== CONTAINER STATE ===");
        logger.debug("Active user sessions: {}", sessionManager.activeCount());
        sessionManager.getSessionMap().forEach((userId, session) ->
                logger.debug("  - userId: {}, sessionId: {}, isOpen: {}", userId, session.getId(), session.isOpen()));
        logger.debug("Active chatRooms: {}", chatRooms.size());
        chatRooms.forEach((chatRoomId, users) ->
                logger.debug("  - chatRoomId: {}, users: {}", chatRoomId, users));
        logger.debug("=== END CONTAINER STATE ===");
    }
}

