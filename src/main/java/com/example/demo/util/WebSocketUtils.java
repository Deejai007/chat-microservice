package com.example.demo.util;

import org.springframework.web.socket.WebSocketSession;

public class WebSocketUtils {

    private WebSocketUtils() {}

    /**
     * Extracts the userId query parameter from the WebSocket session URI.
     * e.g. ws://host/chat?userId=alice
     */
    public static String extractUserId(WebSocketSession session) {
        String query = session.getUri().getQuery();
        if (query != null && query.contains("userId=")) {
            return query.split("userId=")[1].split("&")[0];
        }
        return null;
    }
}
