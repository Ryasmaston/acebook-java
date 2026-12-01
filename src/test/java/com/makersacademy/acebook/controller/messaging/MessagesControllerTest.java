package com.makersacademy.acebook.controller.messaging;

import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.Message;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.FriendshipRepository;
import com.makersacademy.acebook.repository.MessageRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.websocket.ChatSocketHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MessagesController.class)
@AutoConfigureMockMvc(addFilters = false)
public class MessagesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MessageRepository messageRepository;
    @MockitoBean
    private FriendshipRepository friendshipRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private ChatSocketHandler chatSocketHandler;

    private User me;
    private User bob;
    private User carol;

    @BeforeEach
    public void setUp() {
        me = savedUser(1L, "me@email.com");
        bob = savedUser(2L, "bob@email.com");
        carol = savedUser(3L, "carol@email.com");
        loginAs("me@email.com");
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(3L)).thenReturn(Optional.of(carol));
        when(friendshipRepository.findBetween(me, bob)).thenReturn(Optional.of(accepted(me, bob)));
        when(messageRepository.save(any())).thenAnswer(invocation -> {
            Message m = invocation.getArgument(0);
            if (m.getId() == null) m.setId(100L);
            return m;
        });
    }

    @AfterEach
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testUnreadReturnsCountsPerFriendOnly() throws Exception {
        when(friendshipRepository.findAcceptedFor(me)).thenReturn(List.of(accepted(me, bob)));
        when(messageRepository.countUnreadBySender(me))
                .thenReturn(List.of(unread(2L, 3L), unread(3L, 5L)));

        mockMvc.perform(get("/messages/unread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].friendId").value(2))
                .andExpect(jsonPath("$[0].count").value(3));
    }

    @Test
    public void testUnreadReturnsEmptyListWhenNothingUnread() throws Exception {
        when(friendshipRepository.findAcceptedFor(me)).thenReturn(List.of(accepted(bob, me)));
        when(messageRepository.countUnreadBySender(me)).thenReturn(List.of());

        mockMvc.perform(get("/messages/unread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    public void testHistoryReturnsMessagesOldestFirst() throws Exception {
        when(messageRepository.findConversation(eq(me), eq(bob), any()))
                .thenReturn(List.of(message(11L, bob, me, "second"), message(10L, me, bob, "first")));

        mockMvc.perform(get("/messages/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].content").value("first"))
                .andExpect(jsonPath("$[0].senderId").value(1))
                .andExpect(jsonPath("$[1].content").value("second"))
                .andExpect(jsonPath("$[1].senderId").value(2));
    }

    @Test
    public void testHistoryReturns403WhenNotFriends() throws Exception {
        mockMvc.perform(get("/messages/3")).andExpect(status().isForbidden());
        verify(messageRepository, never()).findConversation(any(), any(), any());
    }

    @Test
    public void testHistoryReturns403WhenFriendshipIsPending() throws Exception {
        when(friendshipRepository.findBetween(me, carol)).thenReturn(Optional.of(new Friendship(me, carol)));
        mockMvc.perform(get("/messages/3")).andExpect(status().isForbidden());
    }

    @Test
    public void testHistoryReturns404WhenFriendDoesNotExist() throws Exception {
        mockMvc.perform(get("/messages/99")).andExpect(status().isNotFound());
    }

    @Test
    public void testHistoryReturns404WhenNoLocalUser() throws Exception {
        loginAs("ghost@email.com");
        mockMvc.perform(get("/messages/2")).andExpect(status().isNotFound());
        verifyNoInteractions(messageRepository);
    }

    @Test
    public void testSendSavesMessageAndPushesToBothUsers() throws Exception {
        mockMvc.perform(post("/messages/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"  Hello Bob  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.content").value("Hello Bob"))
                .andExpect(jsonPath("$.senderId").value(1))
                .andExpect(jsonPath("$.recipientId").value(2));

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(messageRepository).save(captor.capture());
        assertThat(captor.getValue().getSender()).isEqualTo(me);
        assertThat(captor.getValue().getRecipient()).isEqualTo(bob);
        assertThat(captor.getValue().getContent()).isEqualTo("Hello Bob");
        verify(chatSocketHandler).push(eq(2L), any());
        verify(chatSocketHandler).push(eq(1L), any());
    }

    @Test
    public void testSendBlankMessageReturns400() throws Exception {
        mockMvc.perform(post("/messages/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"   \"}"))
                .andExpect(status().isBadRequest());
        verify(messageRepository, never()).save(any());
    }

    @Test
    public void testSendTooLongMessageReturns400() throws Exception {
        String tooLong = "a".repeat(1001);
        mockMvc.perform(post("/messages/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest());
        verify(messageRepository, never()).save(any());
    }

    @Test
    public void testSendToNonFriendReturns403() throws Exception {
        mockMvc.perform(post("/messages/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"Hi\"}"))
                .andExpect(status().isForbidden());
        verify(messageRepository, never()).save(any());
        verifyNoInteractions(chatSocketHandler);
    }

    @Test
    public void testMarkReadPushesReadEventToFriend() throws Exception {
        when(messageRepository.markRead(eq(bob), eq(me), eq(7L), any())).thenReturn(2);

        mockMvc.perform(post("/messages/2/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upToId\": 7}"))
                .andExpect(status().isNoContent());

        verify(chatSocketHandler).push(eq(2L), any(MessagesController.ReadEvent.class));
    }

    @Test
    public void testMarkReadDoesNotPushWhenNothingChanged() throws Exception {
        when(messageRepository.markRead(eq(bob), eq(me), eq(7L), any())).thenReturn(0);

        mockMvc.perform(post("/messages/2/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upToId\": 7}"))
                .andExpect(status().isNoContent());

        verifyNoInteractions(chatSocketHandler);
    }

    @Test
    public void testMarkReadWithoutUpToIdReturns400() throws Exception {
        mockMvc.perform(post("/messages/2/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        verify(messageRepository, never()).markRead(any(), any(), anyLong(), any());
    }

    @Test
    public void testReactAddsReactionAndPushesToBothUsers() throws Exception {
        Message msg = message(7L, bob, me, "Hi");
        when(messageRepository.findById(7L)).thenReturn(Optional.of(msg));

        mockMvc.perform(put("/messages/2/7/reaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emoji\": \"👍\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("REACTION"))
                .andExpect(jsonPath("$.messageId").value(7))
                .andExpect(jsonPath("$.reactions['1']").value("👍"));
        assertThat(msg.getReactions()).containsEntry(1L, "👍");
        verify(chatSocketHandler).push(eq(2L), any());
        verify(chatSocketHandler).push(eq(1L), any());
    }

    @Test
    public void testReactWithNonEmojiReturns400() throws Exception {
        mockMvc.perform(put("/messages/2/7/reaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emoji\": \"lol\"}"))
                .andExpect(status().isBadRequest());
        verify(messageRepository, never()).save(any());
    }

    @Test
    public void testReactToMessageFromAnotherConversationReturns404() throws Exception {
        when(messageRepository.findById(7L)).thenReturn(Optional.of(message(7L, carol, bob, "Not yours")));

        mockMvc.perform(put("/messages/2/7/reaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emoji\": \"👍\"}"))
                .andExpect(status().isNotFound());
        verify(messageRepository, never()).save(any());
    }

    @Test
    public void testReactToMissingMessageReturns404() throws Exception {
        mockMvc.perform(put("/messages/2/7/reaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emoji\": \"👍\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testUnreactRemovesMyReactionOnly() throws Exception {
        Message msg = message(7L, bob, me, "Hi");
        msg.getReactions().put(1L, "👍");
        msg.getReactions().put(2L, "❤️");
        when(messageRepository.findById(7L)).thenReturn(Optional.of(msg));
        mockMvc.perform(delete("/messages/2/7/reaction"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reactions['1']").doesNotExist())
                .andExpect(jsonPath("$.reactions['2']").value("❤️"));

        assertThat(msg.getReactions()).doesNotContainKey(1L);
        verify(messageRepository).save(msg);
    }

    // helpers --

    private User savedUser(Long id, String email) {
        User u = new User(email);
        u.setId(id);
        return u;
    }

    private Friendship accepted(User requester, User addressee) {
        Friendship f = new Friendship(requester, addressee);
        f.setStatus(Friendship.Status.ACCEPTED);
        return f;
    }

    private Message message(Long id, User sender, User recipient, String content) {
        Message m = new Message(sender, recipient, content);
        m.setId(id);
        return m;
    }

    private MessageRepository.UnreadCount unread(Long senderId, Long count) {
        return new MessageRepository.UnreadCount() {
            public Long getSenderId() { return senderId; }
            public Long getUnread() { return count; }
        };
    }

    private void loginAs(String email) {
        OidcIdToken idToken = OidcIdToken.withTokenValue("test-token")
                .subject("auth0|123")
                .claim("email", email)
                .build();
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        DefaultOidcUser principal = new DefaultOidcUser(authorities, idToken);
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(principal, authorities, "okta"));
    }
}
