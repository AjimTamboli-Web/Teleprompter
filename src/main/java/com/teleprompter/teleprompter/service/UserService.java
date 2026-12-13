package com.teleprompter.teleprompter.service;

import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teleprompter.teleprompter.dtos.LoginRequest;
import com.teleprompter.teleprompter.dtos.LoginResponse;
import com.teleprompter.teleprompter.dtos.RegisterUserRequest;
import com.teleprompter.teleprompter.dtos.UserMapper;
import com.teleprompter.teleprompter.dtos.UserResponse;
import com.teleprompter.teleprompter.entity.User;
import com.teleprompter.teleprompter.enums.UserRole;
import com.teleprompter.teleprompter.exception.DuplicateResourceException;
import com.teleprompter.teleprompter.exception.InvalidCredentialsException;
import com.teleprompter.teleprompter.exception.ResourceNotFoundException;
import com.teleprompter.teleprompter.repository.UserRepository;

@Service
public class UserService {

	private final UserRepository userRepo;
	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	private final String dummyPasswordHash;
	
	public UserService(UserRepository repo, UserMapper mapper, PasswordEncoder passwordEncoder, JwtService jwtService) {
		this.userMapper = mapper;
		this.userRepo = repo;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;

		//A dummy hash has been generated once at startup.
		this.dummyPasswordHash = passwordEncoder.encode("dummy-timing-attack-mitigation");
	}

	@Transactional
	public UserResponse registerUser(RegisterUserRequest request) {

		if (userRepo.existsByEmail(request.getEmail())) {
			throw new DuplicateResourceException("User", "email", request.getEmail());
		}

		if (userRepo.existsByPhone(request.getPhone())) {
			throw new DuplicateResourceException("User", "phone", request.getPhone());
		}

		User user = userMapper.toEntity(request);

		user.setRole(UserRole.USER);   // Explicitly enforce USER role on server (prevent mass assignment)

		String hashedPassword = passwordEncoder.encode(request.getPassword());
		user.setPasswordHash(hashedPassword);
		
		
		User userSaved = userRepo.save(user);

		return userMapper.toResponse(userSaved);
	}

	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {

		User user = userRepo.findByEmail(request.email()).orElse(null);

//		he script will run even when the user is null, ensuring that the response time remains consistent.
		String hashToVerify = (user != null) ? user.getPasswordHash() : dummyPasswordHash;
		
		boolean passwordHashMatches = passwordEncoder.matches(request.password(), hashToVerify);
		
		if (user == null || !passwordHashMatches) { // fails slow - BCrypt runs
			throw new InvalidCredentialsException("Invalid email or password");
		}

		String token = jwtService.generateToken(user);
		
		UserResponse userResponse = userMapper.toResponse(user);
		
		return new LoginResponse(token, jwtService.getExpirationSeconds(),userResponse);

	}

		@Transactional(readOnly = true)
		public UserResponse getCurrentUser(UUID currentUserId) {
			User user = userRepo.findById(currentUserId)
					.orElseThrow(() -> new ResourceNotFoundException("User", "id", currentUserId));

			return userMapper.toResponse(user);
		}

	
}
