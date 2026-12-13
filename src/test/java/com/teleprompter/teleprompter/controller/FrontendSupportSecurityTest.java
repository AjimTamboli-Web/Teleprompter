package com.teleprompter.teleprompter.controller;

import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

	import static org.mockito.Mockito.verifyNoInteractions;
	import static org.mockito.Mockito.when;
	import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
	import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
	import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
	import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

	import java.util.List;

	import org.junit.jupiter.api.Test;
	import org.springframework.beans.factory.annotation.Autowired;

	import org.springframework.context.annotation.Import;
	import org.springframework.data.domain.Sort;
	import org.springframework.test.context.TestPropertySource;
	import org.springframework.test.context.bean.override.mockito.MockitoBean;
	import org.springframework.test.web.servlet.MockMvc;

	import com.teleprompter.teleprompter.config.SecurityConfig;
	import com.teleprompter.teleprompter.repository.CityRepository;
	import com.teleprompter.teleprompter.security.SecurityErrorHandler;
	import com.teleprompter.teleprompter.service.DeliveryRequestService;
	import com.teleprompter.teleprompter.service.JourneyService;
	import com.teleprompter.teleprompter.service.ParcelServiceImpl;
	import com.teleprompter.teleprompter.service.UserService;
    import com.teleprompter.teleprompter.service.JwtService;
	
	
	@WebMvcTest({
			JourneyController.class,
			ParcelController.class,
			DeliveryRequestController.class,
			UserController.class,
			CityController.class
	})
	@Import({SecurityConfig.class, SecurityErrorHandler.class, JwtService.class})
	@TestPropertySource(properties = {
			"jwt.secret=cDRzMnQxLXNlY3VyaXR5LXNsaWNlLXRlc3Qta2V5LWF0LWxlYXN0LTMyLWJ5dGVz",
			"jwt.expiration-minutes=60",
			"cors.allowed-origins=http://localhost:5173"
	})
	class FrontendSupportSecurityTest {

		@Autowired
		private MockMvc mockMvc;

		@MockitoBean
		private JourneyService journeyService;

		@MockitoBean
		private ParcelServiceImpl parcelService;

		@MockitoBean
		private DeliveryRequestService deliveryRequestService;

		@MockitoBean
		private UserService userService;

		@MockitoBean
		private CityRepository cityRepository;

		@Test
		void myEndpoints_withoutToken_return401() throws Exception {
			mockMvc.perform(get("/api/journeys/mine")).andExpect(status().isUnauthorized());
			mockMvc.perform(get("/api/parcels/mine")).andExpect(status().isUnauthorized());
			mockMvc.perform(get("/api/delivery-requests/mine")).andExpect(status().isUnauthorized());
			mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());

			verifyNoInteractions(journeyService, parcelService, deliveryRequestService, userService);
		}

		@Test
		void citiesEndpoint_withoutToken_isPublicAndReturns200() throws Exception {
			when(cityRepository.findAll(Sort.by("cityName").ascending())).thenReturn(List.of());

			mockMvc.perform(get("/api/cities"))
					.andExpect(status().isOk());
		}

		@Test
		void corsPreflight_fromAllowedOrigin_succeeds() throws Exception {
			mockMvc.perform(options("/api/journeys/mine")
							.header("Origin", "http://localhost:5173")
							.header("Access-Control-Request-Method", "GET")
							.header("Access-Control-Request-Headers", "Authorization"))
					.andExpect(status().isOk())
					.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
		}

		@Test
		void corsPreflight_fromDisallowedOrigin_isRejectedWith403() throws Exception {
			mockMvc.perform(options("/api/journeys/mine")
							.header("Origin", "http://example.com")
							.header("Access-Control-Request-Method", "GET")
							.header("Access-Control-Request-Headers", "Authorization"))
					.andExpect(status().isForbidden());
		}
	}

