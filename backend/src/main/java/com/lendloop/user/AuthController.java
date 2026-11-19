package com.lendloop.user;

import com.lendloop.common.ApiException;
import com.lendloop.security.CurrentUser;
import com.lendloop.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Sign-in, registration and e-mail verification. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final VerificationService verification;
    private final UserService users;
    private final JwtService jwt;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, VerificationService verification, UserService users, JwtService jwt,
                          CurrentUser currentUser) {
        this.auth = auth;
        this.verification = verification;
        this.users = users;
        this.jwt = jwt;
        this.currentUser = currentUser;
    }

    @PostMapping("/login")
    public UserDtos.AuthResponse login(@Valid @RequestBody UserDtos.LoginRequest request) {
        User user = auth.login(request.login(), request.password());
        return new UserDtos.AuthResponse(jwt.issueToken(user), users.me(user), null);
    }

    /** Creates the account, signs the student in and e-mails the first verification code. */
    @PostMapping("/register")
    public UserDtos.AuthResponse register(@Valid @RequestBody UserDtos.RegisterRequest request) {
        User user = auth.register(request);
        VerificationService.Dispatch dispatch;
        try {
            dispatch = verification.sendCode(user);
        } catch (ApiException e) {
            dispatch = null; // the account exists; the student can request the code again
        }
        return new UserDtos.AuthResponse(jwt.issueToken(user), users.me(user), dispatch);
    }

    @GetMapping("/me")
    public UserDtos.Me me() {
        return users.me(currentUser.get());
    }

    @PostMapping("/verification/send")
    public VerificationService.Dispatch sendCode() {
        return verification.sendCode(currentUser.get());
    }

    @PostMapping("/verification/verify")
    public UserDtos.Me verify(@Valid @RequestBody UserDtos.CodeRequest request) {
        User me = currentUser.get();
        VerificationService.CheckResult result = verification.checkCode(me, request.code());
        if (!result.verified()) {
            throw ApiException.badRequest(result.problem());
        }
        return users.me(me);
    }

    /** Demo mode only: the verification e-mails "sent" to the signed-in student. */
    @GetMapping("/verification/inbox")
    public List<UserDtos.OutboxMessage> inbox() {
        return users.demoInbox(currentUser.get());
    }

    @PostMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody UserDtos.ChangePasswordRequest request) {
        auth.changePassword(currentUser.get(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
