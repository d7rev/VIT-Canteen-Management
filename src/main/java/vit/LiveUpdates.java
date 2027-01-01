package vit;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Configuration
@EnableWebSocket
class LiveUpdates extends TextWebSocketHandler implements WebSocketConfigurer {
    record Changed() {}
    private final Set<WebSocketSession> clients = ConcurrentHashMap.newKeySet();

    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/live");
    }
    public void afterConnectionEstablished(WebSocketSession client) { clients.add(client); }
    public void afterConnectionClosed(WebSocketSession client, CloseStatus status) { clients.remove(client); }

    // Broadcast only an invalidation, then let HTTP enforce each viewer's access.
    @TransactionalEventListener
    public void changed(Changed event) {
        for (var client : clients) {
            try {
                synchronized (client) {
                    if (client.isOpen()) client.sendMessage(new TextMessage("refresh"));
                }
            } catch (IOException | IllegalStateException ignored) {
                clients.remove(client);
            }
        }
    }
}
