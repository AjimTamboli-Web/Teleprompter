package com.teleprompter.teleprompter.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.teleprompter.teleprompter.config.SecurityConfig;
import com.teleprompter.teleprompter.security.SecurityErrorHandler;
import com.teleprompter.teleprompter.service.JourneyService;

@WebMvcTest(JourneyController.class)   // only main gate turn on
@Import({SecurityConfig.class, SecurityErrorHandler.class}) // apply our rules
@TestPropertySource(properties = "jwt.secret=9kUHWQ9pAOfYGSaYmtphAwscGv1DNafKwVaBpuGK1Eg=")  // new test-only 32-byte Base64
public class JourneyControllerSecurityTest {

	@Autowired
	private MockMvc mockMvc;  // Fake Postman without server 
	
	@MockitoBean     // create a dummy service
	private JourneyService journeyService;
	
	@Test
	void getJourneyById_withoutToken_return401Json() throws Exception{
		
		mockMvc.perform(get("/api/journeys/1")) // GET request sent in Postman (without token) 
		.andExpect(status().isUnauthorized())    // checking 401 came or not
        .andExpect(jsonPath("$.status").value(401))  //  Checked that the JSON contains "status": 401
        .andExpect(jsonPath("$.message").value("Authentication is required or the token is invalid."));

		verifyNoInteractions(journeyService);
		 
	}
	
	
}
