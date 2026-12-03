package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.FriendshipRepository;
import com.makersacademy.acebook.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/friends")
public class FriendshipController {

    public record FriendResponse(Long id, String username, String profilePictureUrl) {
        static FriendResponse from(User u) {
            return new FriendResponse(
                    u.getId(),
                    u.getUsername(),
                    u.getProfilePictureUrl()
            );
        }
    }

    public record RequestResponse(Long requestId, FriendResponse from, FriendResponse to) {
        static RequestResponse from(Friendship f) {
            return new RequestResponse(f.getId(),
                    FriendResponse.from(f.getRequester()),
                    FriendResponse.from(f.getAddressee()));
        }
    }

    @Autowired
    FriendshipRepository friendshipRepository;
    @Autowired
    UserRepository userRepository;

    @GetMapping
    public List<FriendResponse> friends(@AuthenticationPrincipal OidcUser principal) {
        User me = currentUser(principal);
        return friendshipRepository.findAcceptedFor(me).stream()
                .map(f -> f.getRequester().getId().equals(me.getId()) ? f.getAddressee() : f.getRequester())
                .map(FriendResponse::from)
                .toList();
    }

    private static final int MAX_SUGGESTIONS = 6;

    @GetMapping("/suggestions")
    public List<FriendResponse> suggestions(@AuthenticationPrincipal OidcUser principal) {
        User me = currentUser(principal);
        Set<Long> excluded = new HashSet<>();
        excluded.add(me.getId());
        friendshipRepository.findAcceptedFor(me).forEach(f -> {
            excluded.add(f.getRequester().getId());
            excluded.add(f.getAddressee().getId());
        });
        friendshipRepository.findByAddresseeAndStatus(me, Friendship.Status.PENDING)
                .forEach(f -> excluded.add(f.getRequester().getId()));
        friendshipRepository.findByRequesterAndStatus(me, Friendship.Status.PENDING)
                .forEach(f -> excluded.add(f.getAddressee().getId()));
        return userRepository.findAll().stream()
                .filter(User::isEnabled)
                .filter(u -> !excluded.contains(u.getId()))
                .limit(MAX_SUGGESTIONS)
                .map(FriendResponse::from)
                .toList();
    }

    @GetMapping("/requests/incoming")
    public List<RequestResponse> incoming(@AuthenticationPrincipal OidcUser principal) {
        return friendshipRepository
                .findByAddresseeAndStatus(currentUser(principal), Friendship.Status.PENDING)
                .stream().map(RequestResponse::from).toList();
    }

    @GetMapping("/requests/outgoing")
    public List<RequestResponse> outgoing(@AuthenticationPrincipal OidcUser principal) {
        return friendshipRepository
                .findByRequesterAndStatus(currentUser(principal), Friendship.Status.PENDING)
                .stream().map(RequestResponse::from).toList();
    }

    @PostMapping("/requests/{userId}")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse send(@AuthenticationPrincipal OidcUser principal, @PathVariable Long userId) {
        User me = currentUser(principal);
        if (me.getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot add yourself");
        }
        User other = findUser(userId);
        friendshipRepository.findBetween(me, other).ifPresent(f -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    f.getStatus() == Friendship.Status.ACCEPTED
                            ? "You are already friends"
                            : "A request between you is already pending");
        });
        try {
            return RequestResponse.from(friendshipRepository.saveAndFlush(new Friendship(me, other)));
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A request between you already exists");
        }
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse sendByUsername(@AuthenticationPrincipal OidcUser principal,
                                          @RequestParam String username) {
        User other = userRepository.findUserByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return send(principal, other.getId());
    }

    @PostMapping("/requests/{requestId}/accept")
    @Transactional
    public FriendResponse accept(@AuthenticationPrincipal OidcUser principal, @PathVariable Long requestId) {
        User me = currentUser(principal);
        Friendship request = findPending(requestId);
        if (!request.getAddressee().getId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found");
        }
        request.setStatus(Friendship.Status.ACCEPTED);
        return FriendResponse.from(request.getRequester());
    }

    @DeleteMapping("/requests/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void declineOrCancel(@AuthenticationPrincipal OidcUser principal, @PathVariable Long requestId) {
        User me = currentUser(principal);
        Friendship request = findPending(requestId);
        boolean involved = request.getRequester().getId().equals(me.getId())
                || request.getAddressee().getId().equals(me.getId());
        if (!involved) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found");
        }
        friendshipRepository.delete(request);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void unfriend(@AuthenticationPrincipal OidcUser principal, @PathVariable Long userId) {
        Friendship friendship = friendshipRepository.findBetween(currentUser(principal), findUser(userId))
                .filter(f -> f.getStatus() == Friendship.Status.ACCEPTED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "You are not friends"));
        friendshipRepository.delete(friendship);
    }

    private User currentUser(OidcUser principal) {
        return userRepository.findUserByEmail(principal.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Friendship findPending(Long id) {
        return friendshipRepository.findById(id)
                .filter(f -> f.getStatus() == Friendship.Status.PENDING)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
    }
}