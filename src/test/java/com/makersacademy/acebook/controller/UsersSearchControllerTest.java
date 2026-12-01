package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest()
@AutoConfigureMockMvc
public class UsersSearchControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void searchWhenUnauthenticatedRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/users/search").param("query", "alice"))
                .andExpect(status().is3xxRedirection());

        verifyNoInteractions(userRepository);
    }

    @Test
    @WithMockUser
    void searchWhenQueryMissingReturnsTooShortAndSkipsRepository() throws Exception {
        mockMvc.perform(get("/users/search"))
                .andExpect(status().isOk())
                .andExpect(view().name("fragments/user-search :: results-list"))
                .andExpect(model().attribute("tooShort", true))
                .andExpect(content().string(not(containsString("<ul"))));

        verifyNoInteractions(userRepository);
    }

    @Test
    @WithMockUser
    void searchWhenQueryIsOneCharacterAfterTrimReturnsTooShortAndSkipsRepository() throws Exception {
        mockMvc.perform(get("/users/search").param("query", "  a  "))
                .andExpect(status().isOk())
                .andExpect(view().name("fragments/user-search :: results-list"))
                .andExpect(model().attribute("tooShort", true))
                .andExpect(content().string(not(containsString("<ul"))));

        verifyNoInteractions(userRepository);
    }

    @Test
    @WithMockUser
    void searchWhenQueryIsTwoCharactersQueriesRepository() throws Exception {
        when(userRepository.fuzzySearch("ex")).thenReturn(List.of());

        mockMvc.perform(get("/users/search").param("query", "ex"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("tooShort", false));

        verify(userRepository).fuzzySearch("ex");
    }

    @Test
    @WithMockUser
    void searchWhenMatchesFoundUsersLinkedInFragment() throws Exception {
        UserRepository.UserSearchProjection bob = projection(21L, "bobby");
        UserRepository.UserSearchProjection bobert = projection(42L, "bobert");
        when(userRepository.fuzzySearch("bob")).thenReturn(List.of(bob, bobert));

        mockMvc.perform(get("/users/search").param("query", "  bob  "))
                .andExpect(status().isOk())
                .andExpect(view().name("fragments/user-search :: results-list"))
                .andExpect(model().attribute("tooShort", false))
                .andExpect(content().string(containsString("bobby")))
                .andExpect(content().string(containsString("href=\"/profile/21\"")))
                .andExpect(content().string(containsString("bobert")))
                .andExpect(content().string(containsString("href=\"/profile/42\"")));

        verify(userRepository).fuzzySearch("bob");
    }

    @Test
    @WithMockUser
    void search_whenNoMatchesFound_rendersEmptyStateMessage() throws Exception {
        when(userRepository.fuzzySearch("unknown")).thenReturn(List.of());

        mockMvc.perform(get("/users/search").param("query", "unknown"))
                .andExpect(status().isOk())
                .andExpect(view().name("fragments/user-search :: results-list"))
                .andExpect(model().attribute("tooShort", false))
                .andExpect(content().string(containsString("No users found")));

        verify(userRepository).fuzzySearch("unknown");
    }

    //Accesses intermediate interface I made to return partial user object
    private UserRepository.UserSearchProjection projection(Long id, String username) {
        return new UserRepository.UserSearchProjection() {
            @Override
            public Long getId() {
                return id;
            }

            @Override
            public String getUsername() {
                return username;
            }
        };
    }

}
