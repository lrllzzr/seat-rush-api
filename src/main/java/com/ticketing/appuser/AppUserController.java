package com.ticketing.appuser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class AppUserController {
    private final AppUserService service;

    public AppUserController(AppUserService service) {
        this.service = service;
    }

    public record SignupRequest(
            @NotBlank(message = "loginId 는 필수입니다.") @Size(max = 50, message = "loginId 는 50자 이하입니다.") String loginId,
            @NotBlank(message = "password 는 필수입니다.") @Size(min = 4, max = 72, message = "password 는 4~72자입니다.") String password) {}

    public record UserResponse(Long id, String loginId) {}

    public record LoginRequest(
            @NotBlank(message = "loginId 는 필수입니다.") String loginId,
            @NotBlank(message = "password 는 필수입니다.") String password) {}

    public record LoginResponse(String token, String loginId) {}

    @PostMapping("/login")
    public LoginResponse login(@RequestBody @Valid LoginRequest req) {
        return new LoginResponse(service.login(req.loginId(), req.password()), req.loginId());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse signup(@RequestBody @Valid SignupRequest req) {
        AppUser u = service.signup(req.loginId(), req.password());
        return new UserResponse(u.getId(), u.getLoginId());
    }
}
