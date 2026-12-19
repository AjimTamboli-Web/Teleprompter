package com.teleprompter.teleprompter.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.teleprompter.teleprompter.dtos.CreateParcelRequest;
import com.teleprompter.teleprompter.dtos.ParcelResponse;
import com.teleprompter.teleprompter.dtos.UpdateParcelRequest;
import com.teleprompter.teleprompter.security.SecurityUtils;
import com.teleprompter.teleprompter.service.ParcelServiceImpl;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Tag(name = "Parcels", description = "Publish, search, and manage sender parcels")
@RestController
@RequestMapping("/api/parcels")
public class ParcelController {

	
	private final ParcelServiceImpl parcelService;
	
	// A constant cap has been set to protect the server from heavy load
		private static final int MAX_PAGE_SIZE = 50;
	
	public ParcelController(ParcelServiceImpl service) {
		this.parcelService = service;
	}
	
	@PostMapping
	public ResponseEntity<ParcelResponse> createParcel( @AuthenticationPrincipal Jwt jwt,
														@Valid @RequestBody CreateParcelRequest request){
		
		 UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
	     ParcelResponse responseBody =	parcelService.createParcel(currentUserId,request);
		
	     URI location = ServletUriComponentsBuilder.fromCurrentRequest()
	    		 .path("/{id}")
	    		 .buildAndExpand(responseBody.getId())
	    		 .toUri();
	     
	     return ResponseEntity.created(location).body(responseBody); 
	}
	
	@GetMapping("/{id}")
	public ResponseEntity<ParcelResponse> getParcelById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt ){
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		boolean isAdmin = SecurityUtils.isAdmin(jwt);
		
		ParcelResponse responseBody	= parcelService.getParcelById(id,currentUserId,isAdmin);
		
		return ResponseEntity.status(HttpStatus.OK).body(responseBody);
	}
	
	@Operation(summary = "Get all parcels info")
	@GetMapping
	public ResponseEntity<Page<ParcelResponse>> getAllParcels(@RequestParam(defaultValue = "0") @Min(value = 0) int page,
															  @RequestParam(defaultValue = "10") @Min(value = 1) @Max(value = MAX_PAGE_SIZE) int size,
															  @AuthenticationPrincipal Jwt jwt){
		
		Pageable pageable = PageRequest.of(page, size, Sort.by("id").ascending());
		
//		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		boolean isAdmin = SecurityUtils.isAdmin(jwt); 
		
		Page<ParcelResponse> responseBody = parcelService.getAllParcels(pageable,isAdmin);
		
		return ResponseEntity.ok(responseBody);
		
	}
	
	@Operation(summary = "Update the parcel on perticular info")
	@PatchMapping("/{id}")
	public ResponseEntity<ParcelResponse> updateParcel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
													  @Valid @RequestBody UpdateParcelRequest request){
		
		UUID currentUserId = SecurityUtils.extractUserId(jwt);
		
		ParcelResponse responseBody = parcelService.updateParcel(id,currentUserId, request);
		
		return ResponseEntity.status(HttpStatus.OK).body(responseBody);
		
	}
	
	@PostMapping("/{id}/cancel")
	public ResponseEntity<ParcelResponse> cancelParcel(@PathVariable Long id,  @AuthenticationPrincipal Jwt jwt){
		
		 UUID currentUserId = SecurityUtils.extractUserId(jwt);
		 
		// Decision applied: POST used for cancellation transition instead of misleading DELETE
		ParcelResponse response = parcelService.cancelParcel(id,currentUserId);
		return ResponseEntity.ok(response);
	}
	
		@Operation(summary = "List parcels created by the current user")
		@GetMapping("/mine")
		public ResponseEntity<Page<ParcelResponse>> getMyParcels(
				@AuthenticationPrincipal Jwt jwt,
				@RequestParam(defaultValue = "0") @Min(value = 0) int page,
				@RequestParam(defaultValue = "10") @Min(value = 1) @Max(value = MAX_PAGE_SIZE) int size) {
			UUID currentUserId = SecurityUtils.extractUserId(jwt);
			Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
			return ResponseEntity.ok(parcelService.getMyParcels(currentUserId, pageable));
		}

}
