package com.teleprompter.teleprompter.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.teleprompter.teleprompter.dtos.LoginRequest;
import com.teleprompter.teleprompter.dtos.LoginResponse;
import com.teleprompter.teleprompter.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Authentication",description = "User login and JWT token issuing")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final UserService userService;
	
	public AuthController(UserService userService) {
		this.userService = userService;
	}
	
	@SecurityRequirements
	@Operation(summary = "Authenticate user and issue JWT access token")
	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request){
		
		LoginResponse response = userService.login(request);
		
		return ResponseEntity.ok(response);
		
	}
	
}
