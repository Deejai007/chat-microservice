package com.example.demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single source of truth for all active WebSocket sessions.
 * Injected into both ChatWebSocketHandler and ChatService.
 */
@Component
public class SessionManager {

    private static final Logger logger = LoggerFactory.getLogger(SessionManager.class);

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    public void register(String userId, WebSocketSession session) {
        sessions.put(userId, session);
        logger.info("Session registered: userId={}, sessionId={}", userId, session.getId());
    }

    public void unregister(String userId) {
        WebSocketSession removed = sessions.remove(userId);
        if (removed != null) {
            logger.info("Session unregistered: userId={}, sessionId={}", userId, removed.getId());
        }
    }

    public Optional<WebSocketSession> getSession(String userId) {
        return Optional.ofNullable(sessions.get(userId));
    }   

    public Collection<WebSocketSession> getActiveSessions() {
        return Collections.unmodifiableCollection(sessions.values());
    }

    /** Returns an unmodifiable view of the userId → session map. */
    public Map<String, WebSocketSession> getSessionMap() {
        return Collections.unmodifiableMap(sessions);
    }

    public int activeCount() {
        return sessions.size();
    }
}
