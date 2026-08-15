# ChatMS — Real-time Chat Microservice

A lightweight Spring Boot WebSocket microservice that powers real-time private and broadcast messaging. Part of the Treiwo platform, running alongside the Node.js auth backend.

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Runtime | Java 17 |
| Framework | Spring Boot 3.5 |
| WebSocket | Spring WebSocket (Tomcat) |
| Serialization | Jackson + JavaTimeModule |
| Build | Gradle 8.7 |
| Container | Docker (eclipse-temurin:17) |

---

## Architecture

```
com.example.demo
├── controller/         → HTTP health/home endpoint
├── service/
│   ├── SessionManager  → Single source-of-truth for active WS sessions
│   └── ChatService     → Private message & broadcast delivery logic
├── websocket/
│   ├── ChatWebSocketHandler     → Lifecycle & message routing
│   └── JwtHandshakeInterceptor  → (optional) JWT validation at handshake
├── config/             → WebSocketConfig — registers /chat endpoint
├── dto/                → ChatMessageDto (client → server payload)
├── model/              → ChatMessage (server-side entity)
├── exception/          → GlobalExceptionHandler
├── util/               → WebSocketUtils (userId extraction)
└── DemoApplication.java
```

---

## How It Works

### Connection
Client connects via WebSocket:
```
ws://localhost:5679/chat?userId=<userId>
```
Server registers the session in `SessionManager` keyed by `userId`.

### Sending a Message
Client sends a JSON text frame:
```json
{
  "receiver": "456",
  "content": "Hey!",
  "messageType": "PRIVATE"
}
```

### Delivery
`ChatWebSocketHandler` parses the DTO, sets the `sender` from session attributes, and calls `ChatService`. The service looks up the receiver's session in `SessionManager` and calls `session.sendMessage(...)`.

### Received Message Shape
```json
{
  "sender": "123",
  "receiver": "456",
  "content": "Hey!",
  "messageType": "PRIVATE",
  "timestamp": "2026-07-30T21:23:12.971"
}
```

### Broadcast
If `receiver` is null/empty, the message is broadcast to all active sessions.

---

## SessionManager — Key Design Decision

Instead of spreading session maps across classes, all active `WebSocketSession` objects live in one `ConcurrentHashMap` inside `SessionManager`. Both `ChatWebSocketHandler` and `ChatService` inject it.

```
userId → WebSocketSession
```

Benefits: no duplicate maps, no circular deps, easy debugging via logs.

---

## Resilience Design

- Every `session.sendMessage(...)` call is wrapped in `try/catch` — a failed delivery logs an error but does **not** close the sender's connection.
- Handler lifecycle methods do **not** declare `throws IOException` — checked exceptions are caught and logged.
- Jackson configured with `JavaTimeModule` to handle `java.time.*` timestamp fields.

---

## Running Locally

### Standalone
```bash
./gradlew bootRun
```
Service starts on `http://localhost:5679`.

### Docker (standalone)
```bash
docker build -t chatms:latest .
docker run -d --name chatms -p 5679:5679 chatms:latest
```

### Docker Compose (with auth stack)
Run from the `auth` project directory:
```bash
docker-compose up -d --build
```
This starts all 5 services: `app`, `worker`, `redis`, `postgres`, `chatms`.

---

## Ports

| Service | Port |
|---------|------|
| ChatMS (WebSocket + HTTP) | **5679** |

---

## Environment / Config

`src/main/resources/application.properties`:
```properties
server.port=5679
logging.level.root=INFO
logging.level.com.example.demo=DEBUG
```

---

## WebSocket Smoke Test

A Node.js smoke test is included under `temp-ws-test/ws-smoke.js`.

```bash
cd temp-ws-test
npm install
node ws-smoke.js
```

Opens two clients (userId=100 and 200), sends a private message from 100→200, and prints `SUCCESS` if delivered.

---

## API Routes

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/` | Health check / home |
| WS | `/chat?userId=<id>` | WebSocket connection |

---

## Known Limitations / Next Steps

- WebSocket handshake uses `?userId` query param — **not secure for production**. Enable `JwtHandshakeInterceptor` to validate JWT at handshake time.
- No message persistence (no DB writes). Add a repository layer for chat history.
- No delivery ACKs — client has no confirmation the message reached the recipient.
- MongoDB config not in use yet (connection refused logs are noise for now).

---

## Contributing

Part of the Treiwo platform. Raise a PR or open an issue to contribute.

---

## License

MIT
