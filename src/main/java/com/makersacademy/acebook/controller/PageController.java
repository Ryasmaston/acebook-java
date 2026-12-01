package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

@Controller
public class PageController {

	@Autowired
	UserRepository userRepository;

	@GetMapping(value = "/")
	public RedirectView index() {
		return new RedirectView("/posts");
	}

	@GetMapping("/friends-page")
	public String friendsPage() {
		return "friends";
	}

	@GetMapping("/account-settings")
	public String accountSettingsPage(@AuthenticationPrincipal OidcUser principal, Model model) {
		User user = userRepository.findUserByEmail(principal.getEmail())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		model.addAttribute("user", user);
		return "account-settings";
	}
}