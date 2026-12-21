package com.teleprompter.teleprompter.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

import com.teleprompter.teleprompter.dtos.CreateDeliveryRequest;
import com.teleprompter.teleprompter.dtos.DeliveryRequestResponse;
import com.teleprompter.teleprompter.security.SecurityUtils;
import com.teleprompter.teleprompter.service.DeliveryRequestService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Tag(name = "Delivery Requests", description = "Manage parcel delivery requests and lifecycle transitions")
@RestController
@RequestMapping("/api/delivery-requests")
public class DeliveryRequestController {

	// A constant cap has been set to protect the server from heavy load
		private static final int MAX_PAGE_SIZE = 50;
	
	private final DeliveryRequestService requestService;

	public DeliveryRequestController(DeliveryRequestService service) {
		this.requestService = service;
	}

	@Operation(summary = "Create a delivery request")
	@PostMapping
	public ResponseEntity<DeliveryRequestResponse> createRequest(@AuthenticationPrincipal Jwt jwt,
														@Valid @RequestBody CreateDeliveryRequest request) {

		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse responseBody = requestService.createDeliveryRequest(currentUserId,request);

		URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
				.buildAndExpand(responseBody.getId()).toUri();

		return ResponseEntity.created(location).body(responseBody);

	}

	@Operation(summary = "Get delivery request by ID")
	@GetMapping("/{id}")
	public ResponseEntity<DeliveryRequestResponse> getRequestById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {

		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse response = requestService.getDeliveryRequestById(id,currentUserId);

		return ResponseEntity.ok(response);
	}

	@Operation(summary = "Accept a pending delivery request")
	@PostMapping("/{id}/accept")
	public ResponseEntity<DeliveryRequestResponse> acceptRequest(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		DeliveryRequestResponse response = requestService.acceptRequest(id,currentUserId);
		return ResponseEntity.ok(response);
	}

	@Operation(summary = "Reject a pending delivery request")
	@PostMapping("/{id}/reject")
	public ResponseEntity<DeliveryRequestResponse> rejectRequest(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {

		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse response = requestService.rejectRequest(id,currentUserId);
		return ResponseEntity.ok(response);
	}

	@Operation(summary = "Cancel a delivery request")
	@PostMapping("/{id}/cancel")
	public ResponseEntity<DeliveryRequestResponse> cancelRequest(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {

		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse response = requestService.cancelRequest(id, currentUserId	);
		return ResponseEntity.ok(response);
	}

	@Operation(summary = "List delivery requests for a journey")
	@GetMapping
	public ResponseEntity<Page<DeliveryRequestResponse>> getListByJourney(@RequestParam Long journeyId,
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "10") @Min(1) @Max(MAX_PAGE_SIZE) int size) {

//		 Stable Ordering Pattern: Sort by ID (or creation date) first, and then use an ID as a tie-breaker.
//		This ensures that the paging result remains completely stable and consistent (deterministic) every time.
		Pageable pageable = PageRequest.of(page, size, Sort.by("id").ascending());
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		Page<DeliveryRequestResponse> responsePage = requestService.getListByJourney(journeyId,currentUserId, pageable);
		
		return ResponseEntity.ok(responsePage);
	}

	@Operation(summary = "Mark parcel as picked up")
	@PostMapping("/{id}/pickup")
	public ResponseEntity<DeliveryRequestResponse> pickupRequest(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){
		 
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse response = requestService.pickupRequest(id,currentUserId);
		return ResponseEntity.ok(response);
	}
	
	@Operation(summary = "Mark parcel as in transit")
	@PostMapping("/{id}/in-transit")
	public ResponseEntity<DeliveryRequestResponse> transitRequest(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt){

		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse response = requestService.transitRequest(id,currentUserId);
		return ResponseEntity.ok(response);
	}
	
	@Operation(summary = "Mark parcel as delivered")
	@PostMapping("/{id}/deliver")
	public ResponseEntity<DeliveryRequestResponse> deliverRequest(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt){
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		DeliveryRequestResponse response = requestService.deliverRequest(id, currentUserId);
		return ResponseEntity.ok(response);
	}
	

		@Operation(summary = "List delivery requests sent or received by the current user")
		@GetMapping("/mine")
		public ResponseEntity<Page<DeliveryRequestResponse>> getMyDeliveryRequests(
				@AuthenticationPrincipal Jwt jwt,
				@RequestParam(defaultValue = "0") @Min(value = 0) int page,
				@RequestParam(defaultValue = "10") @Min(value = 1) @Max(MAX_PAGE_SIZE) int size) {
			UUID currentUserId = SecurityUtils.extractUserId(jwt);
			Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
			return ResponseEntity.ok(requestService.getMyDeliveryRequests(currentUserId, pageable));
		}

}
