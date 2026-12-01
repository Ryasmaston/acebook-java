package com.makersacademy.acebook.controller.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ChatController.class)
@AutoConfigureMockMvc(addFilters = false)
public class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void testChatPageRendersChatView() throws Exception {
        mockMvc.perform(get("/chat/2"))
                .andExpect(status().isOk())
                .andExpect(view().name("chat"));
    }

    @Test
    public void testChatPageAddsFriendIdToModel() throws Exception {
        mockMvc.perform(get("/chat/2"))
                .andExpect(model().attribute("friendId", 2L));
    }

    @Test
    public void testChatPageReturns400ForNonNumericFriendId() throws Exception {
        mockMvc.perform(get("/chat/not-a-number"))
                .andExpect(status().isBadRequest());
    }
}
