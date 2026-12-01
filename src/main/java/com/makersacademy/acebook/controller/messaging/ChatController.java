package com.makersacademy.acebook.controller.messaging;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/chat")
public class ChatController {

    @GetMapping("/{friendId}")
    public String chatPage(@PathVariable Long friendId, Model model) {
        model.addAttribute("friendId", friendId);
        return "chat";
    }
}