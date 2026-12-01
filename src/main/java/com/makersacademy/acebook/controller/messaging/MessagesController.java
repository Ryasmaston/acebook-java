package com.makersacademy.acebook.controller.messaging;

import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.Message;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.FriendshipRepository;
import com.makersacademy.acebook.repository.MessageRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.websocket.ChatSocketHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/messages")
public class MessagesController {

    public record SendMessageRequest(String content) {}
    public record ReadRequest(Long upToId) {}
    public record ReactionRequest(String emoji) {}
    public record UnreadResponse(Long friendId, long count) {}
    public record ReadEvent(String type, Long readerId, Long otherId, Long upToId, Instant readAt) {}
    public record ReactionEvent(String type, Long messageId, Long senderId, Long recipientId,
                                Map<Long, String> reactions) {}

    public record MessageResponse(
            Long id,
            Long senderId,
            Long recipientId,
            String senderProfilePictureUrl,
            String content,
            Instant sentAt,
            Instant readAt,
            Map<Long, String> reactions
    ) {
        static MessageResponse from(Message m) {
            return new MessageResponse(
                    m.getId(),
                    m.getSender().getId(),
                    m.getRecipient().getId(),
                    m.getSender().getProfilePictureUrl(),
                    m.getContent(),
                    m.getSentAt(),
                    m.getReadAt(),
                    new HashMap<>(m.getReactions())
            );
        }
    }

    @Autowired
    MessageRepository messageRepository;
    @Autowired
    FriendshipRepository friendshipRepository;
    @Autowired
    UserRepository userRepository;
    @Autowired
    ChatSocketHandler chatSocketHandler;

    @GetMapping("/unread")
    public List<UnreadResponse> unread(@AuthenticationPrincipal OidcUser principal) {
        User me = currentUser(principal);
        Set<Long> friendIds = friendshipRepository.findAcceptedFor(me).stream()
                .map(f -> f.getRequester().getId().equals(me.getId())
                        ? f.getAddressee().getId()
                        : f.getRequester().getId())
                .collect(Collectors.toSet());
        return messageRepository.countUnreadBySender(me).stream()
                .filter(c -> friendIds.contains(c.getSenderId()))
                .map(c -> new UnreadResponse(c.getSenderId(), c.getUnread()))
                .toList();
    }

    @GetMapping("/{friendId}")
    public List<MessageResponse> history(@AuthenticationPrincipal OidcUser principal,
                                         @PathVariable Long friendId) {
        User me = currentUser(principal);
        User friend = requireFriend(me, friendId);
        List<Message> newestFirst = messageRepository.findConversation(me, friend, PageRequest.of(0, 50));
        List<Message> oldestFirst = new ArrayList<>(newestFirst);
        Collections.reverse(oldestFirst);
        return oldestFirst.stream().map(MessageResponse::from).toList();
    }

    @PostMapping("/{friendId}")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@AuthenticationPrincipal OidcUser principal,
                                @PathVariable Long friendId,
                                @RequestBody SendMessageRequest request) {
        String content = request.content() == null ? "" : request.content().strip();
        if (content.isEmpty() || content.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message must be 1 to 1000 characters");
        }
        User me = currentUser(principal);
        User friend = requireFriend(me, friendId);

        MessageResponse saved = MessageResponse.from(
                messageRepository.save(new Message(me, friend, content)));
        chatSocketHandler.push(friend.getId(), saved);
        chatSocketHandler.push(me.getId(), saved);
        return saved;
    }

    @PostMapping("/{friendId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@AuthenticationPrincipal OidcUser principal,
                         @PathVariable Long friendId,
                         @RequestBody ReadRequest request) {
        if (request.upToId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "upToId is required");
        }
        User me = currentUser(principal);
        User friend = requireFriend(me, friendId);
        Instant now = Instant.now();
        if (messageRepository.markRead(friend, me, request.upToId(), now) > 0) {
            chatSocketHandler.push(friend.getId(),
                    new ReadEvent("READ", me.getId(), friend.getId(), request.upToId(), now));
        }
    }

    @PutMapping("/{friendId}/{messageId}/reaction")
    public ReactionEvent react(@AuthenticationPrincipal OidcUser principal,
                               @PathVariable Long friendId,
                               @PathVariable Long messageId,
                               @RequestBody ReactionRequest request) {
        String emoji = request.emoji();
        if (!looksLikeEmoji(emoji)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reaction must be an emoji");
        }
        User me = currentUser(principal);
        User friend = requireFriend(me, friendId);
        Message message = findInConversation(messageId, me, friend);
        message.getReactions().put(me.getId(), emoji);
        return saveAndAnnounce(message);
    }

    @DeleteMapping("/{friendId}/{messageId}/reaction")
    public ReactionEvent unreact(@AuthenticationPrincipal OidcUser principal,
                                 @PathVariable Long friendId,
                                 @PathVariable Long messageId) {
        User me = currentUser(principal);
        User friend = requireFriend(me, friendId);
        Message message = findInConversation(messageId, me, friend);
        message.getReactions().remove(me.getId());
        return saveAndAnnounce(message);
    }

    private boolean looksLikeEmoji(String emoji) {
        return emoji != null
                && !emoji.isEmpty()
                && emoji.length() <= 32
                && emoji.codePoints().anyMatch(c -> c > 127)
                && emoji.codePoints().noneMatch(c -> Character.isLetter(c) || Character.isWhitespace(c));
    }

    private Message findInConversation(Long messageId, User me, User friend) {
        return messageRepository.findById(messageId)
                .filter(m -> {
                    Long from = m.getSender().getId();
                    Long to = m.getRecipient().getId();
                    return (from.equals(me.getId()) && to.equals(friend.getId()))
                            || (from.equals(friend.getId()) && to.equals(me.getId()));
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
    }

    private ReactionEvent saveAndAnnounce(Message message) {
        Message saved = messageRepository.save(message);
        ReactionEvent event = new ReactionEvent("REACTION", saved.getId(),
                saved.getSender().getId(), saved.getRecipient().getId(),
                new HashMap<>(saved.getReactions()));
        chatSocketHandler.push(event.senderId(), event);
        chatSocketHandler.push(event.recipientId(), event);
        return event;
    }

    private User currentUser(OidcUser principal) {
        return userRepository.findUserByEmail(principal.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private User requireFriend(User me, Long friendId) {
        User other = userRepository.findById(friendId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        friendshipRepository.findBetween(me, other)
                .filter(f -> f.getStatus() == Friendship.Status.ACCEPTED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not friends"));
        return other;
    }
}