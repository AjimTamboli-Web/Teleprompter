package com.teleprompter.teleprompter.controller;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.teleprompter.teleprompter.dtos.CreateJourneyRequest;
import com.teleprompter.teleprompter.dtos.JourneyResponse;
import com.teleprompter.teleprompter.security.SecurityUtils;
import com.teleprompter.teleprompter.service.JourneyService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Tag(name = "Journeys", description = "Publish, search, and manage traveler journeys")
@RestController
@RequestMapping("/api/journeys")
public class JourneyController {


	// A constant cap has been set to protect the server from heavy load
	private static final int MAX_PAGE_SIZE = 50;
	
	private final JourneyService journeyService;

	public JourneyController(JourneyService journeyService) {
		this.journeyService = journeyService;
	}

	@Operation(summary = "Publish a new journey")
	@PostMapping
	public ResponseEntity<JourneyResponse> publishJourney(@AuthenticationPrincipal Jwt jwt,
														@Valid @RequestBody CreateJourneyRequest request) {

		UUID currentUserId = SecurityUtils.extractUserId(jwt); // to get owners id from token 
		
		JourneyResponse responseBody = journeyService.publishJourney(currentUserId,request);

		URI location = ServletUriComponentsBuilder.fromCurrentRequest() // starts from the URL of this POST:
																		// /api/journeys
				.path("/{id}") // appends a template variable
				.buildAndExpand(responseBody.getId()) // fills {id} with the real value
				.toUri();

		// ResponseEntity.created(uri) sets status 201 and the Location header simultaneously.
		return ResponseEntity.created(location).body(responseBody);

	}

	@Operation(summary = "Get journey details by ID")
	@GetMapping("/{id}")
	public ResponseEntity<JourneyResponse> getJourneyById(@PathVariable Long id) {
		
		JourneyResponse responseBody = journeyService.getJourneyById(id);

		return ResponseEntity.ok(responseBody);
	}
	
	@Operation(summary = "Search published journeys by route and date")
	@GetMapping
	public ResponseEntity<Page<JourneyResponse>> searchJourneys(@RequestParam Long sourceCityId,
																@RequestParam Long destinationCityId,
																@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
																@RequestParam(defaultValue = "0") @Min(value = 0,message = "Page index must be greater than or equal to {value}.") int page,
																@RequestParam(defaultValue = "10") @Min(value = 1,message = "Page size must be at least {value}.") @Max(value = MAX_PAGE_SIZE, message = "Page size cannot exceed {value}.") int size){

		Pageable pageable = PageRequest.of(page, size);
		
		Page<JourneyResponse> results = journeyService.searchJourneys(sourceCityId, destinationCityId, date, pageable);
		
		return ResponseEntity.ok(results);
		
	}

	@Operation(summary = "Cancel a journey and cascade-cancel its pending/accepted requests")
	@PostMapping("/{id}/cancel")
	public ResponseEntity<JourneyResponse> cancelJourney(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt){
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		JourneyResponse updatedJourney = journeyService.cancelJourney(id,currentUserId);
		     
		return ResponseEntity.ok(updatedJourney);
	}
	
	@Operation(summary = "Start a published journey")
	@PostMapping("/{id}/start")
	public ResponseEntity<JourneyResponse> startJourney(@PathVariable Long id,  @AuthenticationPrincipal Jwt jwt){
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		JourneyResponse response = journeyService.startJourney(id,currentUserId);
		return ResponseEntity.ok(response);
	}
	
	@Operation(summary = "Complete an in-progress journey")
	@PostMapping("/{id}/complete")
	public ResponseEntity<JourneyResponse> completeJourney(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt){
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		JourneyResponse  response = journeyService.completeJourney(id,currentUserId);
		return ResponseEntity.ok(response);
	}
	
	

		@Operation(summary = "List journeys published by the current user")
		@GetMapping("/mine")
		public ResponseEntity<Page<JourneyResponse>> getMyJourneys(
				@AuthenticationPrincipal Jwt jwt,
				@RequestParam(defaultValue = "0") @Min(value = 0, message = "Page index must be greater than or equal to {value}.") int page,
				@RequestParam(defaultValue = "10") @Min(value = 1, message = "Page size must be at least {value}.") @Max(value = MAX_PAGE_SIZE, message = "Page size cannot exceed {value}.") int size) {
			UUID currentUserId = SecurityUtils.extractUserId(jwt);
			Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
			return ResponseEntity.ok(journeyService.getMyJourneys(currentUserId, pageable));
		}

}
