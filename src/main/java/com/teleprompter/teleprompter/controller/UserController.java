package com.teleprompter.teleprompter.controller;


import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.teleprompter.teleprompter.dtos.RegisterUserRequest;
import com.teleprompter.teleprompter.dtos.UserResponse;
import com.teleprompter.teleprompter.security.SecurityUtils;
import com.teleprompter.teleprompter.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Users",description = "User registration and profile endpoints")
@RestController
@RequestMapping("/api/users")
public class UserController {

	private final UserService userService;
	
	
	public UserController(UserService userService) {
		this.userService = userService;
	}
	
	@SecurityRequirements
	@Operation(summary = "Register a new user account")
	@PostMapping
	public ResponseEntity<UserResponse> registerUser(@Valid @RequestBody RegisterUserRequest request) {
		
		UserResponse response = userService.registerUser(request);
		
		 // TODO: Add Location header
		
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	} 
	
	@Operation(summary = "Get current authenticated user profile")
	@GetMapping("/me")
	public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		UserResponse response = userService.getCurrentUser(currentUserId);
		return ResponseEntity.ok(response);
	}


}
