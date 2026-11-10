package com.teleprompter.teleprompter.security;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

public final class SecurityUtils {

	// creating small helper class for using in every controller-directly to extract id from token using @AuthenticationPrincipal.
	
	private SecurityUtils() {
		
	}
	
	public static UUID extractUserId(Jwt jwt) {
		
		if(jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
			throw new IllegalStateException("Invalid token: missing subject claim.");
		}
		try {
			return UUID.fromString(jwt.getSubject());
		} catch(IllegalArgumentException ex) {
			throw new IllegalStateException("Invalid token: subject is not a valid UUID.", ex);
		}
		
	}
	
	public static boolean isAdmin(Jwt jwt) {
		return jwt != null && "ADMIN".equals(jwt.getClaimAsString("role"));
	}
}
