package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.LoginRequest;
import com.neuroforge.nexus.dto.LoginResponse;
import com.neuroforge.nexus.dto.RegisterRequest;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.service.JwtService;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;

    public AuthController(UserService userService, JwtService jwtService) {
        this.userService = userService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfileDto register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request.email(), request.password());
    }
}
