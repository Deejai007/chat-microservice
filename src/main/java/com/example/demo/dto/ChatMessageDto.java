package com.example.demo.dto;

/**
 * Request/Response DTO for WebSocket chat messages (wire format).
 * Sender is set server-side; clients only provide receiver, content, and messageType.
 */
public class ChatMessageDto {

    private String sender;
    private String receiver;
    private String content;
    private String messageType; // "CHAT", "JOIN", "LEAVE"

    public ChatMessageDto() {}

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getReceiver() { return receiver; }
    public void setReceiver(String receiver) { this.receiver = receiver; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getMessageType() { return messageType; }
    public void setMessageType(String messageType) { this.messageType = messageType; }
}
