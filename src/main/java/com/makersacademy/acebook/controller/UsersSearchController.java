package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.repository.UserRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class UsersSearchController {

    private final UserRepository userRepository;

    public UsersSearchController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/users/search")
    public String search(@RequestParam(defaultValue = "") final String query, Model model) {
        String cleanedQuery = query.trim();

        if (cleanedQuery.length() < 2) {
            model.addAttribute("results", List.of());
            model.addAttribute("tooShort", true);
        } else {
            model.addAttribute("results", userRepository.fuzzySearch(cleanedQuery));
            model.addAttribute("tooShort", false);
        }

        return "fragments/user-search :: results-list";
    }
}