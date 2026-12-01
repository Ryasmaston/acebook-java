package com.makersacademy.acebook.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.FriendshipRepository;
import com.makersacademy.acebook.repository.UserRepository;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatSocketHandler extends TextWebSocketHandler {

    private record Connection(Long userId, WebSocketSession session) {
    }

    private record TypingRequest(String type, Long recipientId) {
    }

    private record TypingEvent(String type, Long senderId) {
    }

    private final Map<String, Connection> connections = new ConcurrentHashMap<>();
    private final UserRepository userRepository;
    private final FriendshipRepository friendshipRepository;
    private final ObjectMapper objectMapper;

    public ChatSocketHandler(
            UserRepository userRepository,
            FriendshipRepository friendshipRepository,
            ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.friendshipRepository = friendshipRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        User user = null;
        if (session.getPrincipal() instanceof OAuth2AuthenticationToken token
                && token.getPrincipal() instanceof OidcUser oidcUser) {
            user = userRepository.findUserByEmail(oidcUser.getEmail()).orElse(null);
        }
        if (user == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        connections.put(session.getId(), new Connection(
                user.getId(),
                new ConcurrentWebSocketSessionDecorator(session, 5000, 64 * 1024)
        ));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        Connection connection = connections.get(session.getId());
        if (connection == null) return;
        TypingRequest request = objectMapper.readValue(
                message.getPayload(),
                TypingRequest.class
        );
        if (request.recipientId() == null) return;
        if (!request.type().equals("TYPING") &&
                !request.type().equals("STOP_TYPING")) {
            return;
        }
        User sender = userRepository.findById(connection.userId()).orElse(null);
        User recipient = userRepository.findById(request.recipientId()).orElse(null);
        if (sender == null || recipient == null) return;
        boolean areFriends = friendshipRepository.findBetween(sender, recipient)
                .filter(f -> f.getStatus() == Friendship.Status.ACCEPTED)
                .isPresent();
        if (!areFriends) return;
        TypingEvent event = new TypingEvent(
                request.type(),
                sender.getId()
        );
        push(recipient.getId(), event);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        connections.remove(session.getId());
    }

    public void push(Long userId, Object payload) {
        for (Connection connection : connections.values()) {
            if (!connection.userId().equals(userId)) continue;
            try {
                connection.session().sendMessage(
                        new TextMessage(objectMapper.writeValueAsString(payload))
                );
            } catch (IOException | RuntimeException e) {
                connections.remove(connection.session().getId());
            }
        }
    }
}