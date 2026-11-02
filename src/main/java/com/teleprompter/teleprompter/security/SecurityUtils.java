package com.teleprompter.teleprompter.security;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

public final class SecurityUtils {

	// creating small helper class for using in every controller-directly to extract id from token using @AuthenticationPrincipal.
	
	private SecurityUtils() {
		
	}
	
	public static UUID extractUserId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
	
	
}
