package com.makersacademy.acebook.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class SecurityConfigurationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void loggedOutUserIsSentToLoginForPosts() throws Exception {
        mockMvc.perform(get("/posts"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/oauth2/authorization/*"));
    }

    @Test
    public void loggedInUserCanSeePosts() throws Exception {
        mockMvc.perform(get("/posts")
                        .with(oidcLogin().idToken(token -> token.claim("email", "test@email.com"))))
                .andExpect(status().isOk());
    }

    @Test
    public void logoutSendsUserToAuth0Logout() throws Exception {
        mockMvc.perform(post("/logout").with(oidcLogin()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("v2/logout")))
                .andExpect(header().string("Location", containsString("client_id=")))
                .andExpect(header().string("Location", containsString("returnTo=")));
    }
}