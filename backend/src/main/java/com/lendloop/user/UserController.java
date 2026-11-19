package com.lendloop.user;

import com.lendloop.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The signed-in student's profile and other students' public pages. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService users;
    private final CurrentUser currentUser;

    public UserController(UserService users, CurrentUser currentUser) {
        this.users = users;
        this.currentUser = currentUser;
    }

    @GetMapping("/me/stats")
    public UserDtos.Stats stats() {
        return users.stats(currentUser.get());
    }

    @PutMapping("/me")
    public UserDtos.Me updateProfile(@Valid @RequestBody UserDtos.ProfileRequest request) {
        return users.updateProfile(currentUser.get(), request);
    }

    @PostMapping("/me/avatar")
    public UserDtos.Me uploadAvatar(@RequestParam("image") MultipartFile image) {
        return users.updateAvatar(currentUser.get(), image);
    }

    @DeleteMapping("/me/avatar")
    public UserDtos.Me removeAvatar() {
        return users.removeAvatar(currentUser.get());
    }

    @GetMapping("/{id}")
    public UserService.PublicProfile profile(@PathVariable Long id) {
        return users.publicProfile(currentUser.get(), id);
    }
}
