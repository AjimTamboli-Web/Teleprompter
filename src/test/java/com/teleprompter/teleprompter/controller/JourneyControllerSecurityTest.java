package com.teleprompter.teleprompter.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.teleprompter.teleprompter.config.SecurityConfig;
import com.teleprompter.teleprompter.dtos.JourneyResponse;
import com.teleprompter.teleprompter.entity.User;
import com.teleprompter.teleprompter.enums.UserRole;
import com.teleprompter.teleprompter.security.SecurityErrorHandler;
import com.teleprompter.teleprompter.service.JourneyService;
import com.teleprompter.teleprompter.service.JwtService;

@WebMvcTest(JourneyController.class)  
@Import({SecurityConfig.class, SecurityErrorHandler.class, JwtService.class}) 
@TestPropertySource(properties = { "jwt.secret=9kUHWQ9pAOfYGSaYmtphAwscGv1DNafKwVaBpuGK1Eg=",
								   "jwt.expiration-minutes=60"})
public class JourneyControllerSecurityTest {

	@Autowired
	private MockMvc mockMvc; 
	
	@Autowired
	private JwtService jwtService;
	
	@MockitoBean  
	private JourneyService journeyService;
	
	// Helper method, so every test stays short
	private String tokenFor(UUID userId,UserRole role) {
	    User user = new User();
	    user.setId(userId);
	    user.setRole(role);
	    return jwtService.generateToken(user);
	}
	
	             // --- P2.1: Unauthenticated Tests ---
	@Test
	void getJourneyById_withoutToken_returns401Json() throws Exception{
		
		mockMvc.perform(get("/api/journeys/1")) 
		.andExpect(status().isUnauthorized())    
		.andExpect(header().string("WWW-Authenticate","Bearer"))
        .andExpect(jsonPath("$.status").value(401)) 
        .andExpect(jsonPath("$.message").value("Authentication is required or the token is invalid."));

		verifyNoInteractions(journeyService);
		 
	}
	
	@Test
    void getJourneyById_withInvalidBearerToken_returns401Json() throws Exception {
        mockMvc.perform(get("/api/journeys/1")
                        .header("Authorization", "Bearer abc"))  // sending a authorization header with request which is not a valid 3-part header.payload.signature JWT.
               .andExpect(status().isUnauthorized())
               .andExpect(jsonPath("$.status").value(401))
               .andExpect(jsonPath("$.message").value("Authentication is required or the token is invalid."));
                           // jsonPath("$.message").isNotEmpty() you can use also if you don't want use value
        verifyNoInteractions(journeyService);
    }
	
				// --- P2.2: Authenticated & Authorization Tests ---
	@Test
	void adminEndpoint_withUserToken_returns403AndFixedJsonMessage() throws Exception {
		UUID userId = UUID.randomUUID();
		String userToken = tokenFor(userId,UserRole.USER);
		
		mockMvc.perform(get("/api/admin/anything")
						.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.message").value("You do not have permission to perform this action."));
		
		verifyNoInteractions(journeyService);
							
	}
	
	@Test
	void adminEndpoint_withAdminToken_passesSecurityAndReturns404() throws Exception {
		UUID userId = UUID.randomUUID();
		String userToken = tokenFor(userId,UserRole.ADMIN);
		
		mockMvc.perform(get("/api/admin/anything")
							.header("Authorization", "Bearer " + userToken))
			       .andExpect(status().isNotFound());
		    
		verifyNoInteractions(journeyService);
			       
	}
	
	@Test
	void getJourneyById_withValidUserToken_returns200AndJourneyBody() throws Exception {
		
		String userToken = tokenFor(UUID.randomUUID(),UserRole.USER);
		
		JourneyResponse response = new JourneyResponse();
		response.setId(1L);
		
		when(journeyService.getJourneyById(1L)).thenReturn(response);
		
		mockMvc.perform(get("/api/journeys/1")
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(1));
		
		verify(journeyService).getJourneyById(1L);	
	}
	
//	@Test
//	void getJourneyById_withReassembledOwnToken_isAccepted() throws Exception {
//		String userToken = tokenFor(UUID.randomUUID(), UserRole.USER);
//		String[] userParts = userToken.split("\\.");
//
//		String reassembledUserToken = userParts[0] + "." + userParts[1] + "." + userParts[2];
//		assertEquals(3, reassembledUserToken.split("\\.").length);
//
//		assertEquals(userToken, userParts[0] + "." + userParts[1] + "." + userParts[2]);
//		
//		JourneyResponse response = new JourneyResponse();
//		response.setId(1L);
//		when(journeyService.getJourneyById(1L)).thenReturn(response);
//
//		mockMvc.perform(get("/api/journeys/1")
//						.header("Authorization", "Bearer " + reassembledUserToken))
//				.andExpect(status().isOk())
//				.andExpect(jsonPath("$.id").value(1));
//
//		verify(journeyService).getJourneyById(1L);
//	}

	@Test
	void adminEndpoint_withForgedPayloadEscalationToken_returns401() throws Exception {
		String userToken = tokenFor(UUID.randomUUID(), UserRole.USER);
		String adminToken = tokenFor(UUID.randomUUID(), UserRole.ADMIN);

		String[] userParts = userToken.split("\\.");
		String[] adminParts = adminToken.split("\\.");

		// Proves our split + join assembly logic reproduces the original token
		assertEquals(userToken, userParts[0] + "." + userParts[1] + "." + userParts[2]);
		
		String forgedToken = userParts[0] + "." + adminParts[1] + "." + userParts[2];
		assertEquals(3, forgedToken.split("\\.").length);

		mockMvc.perform(get("/api/admin/anything")
						.header("Authorization", "Bearer " + forgedToken))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("Authentication is required or the token is invalid."));

		verifyNoInteractions(journeyService);
	}

	
}
