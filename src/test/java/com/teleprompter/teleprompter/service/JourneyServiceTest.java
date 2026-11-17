package com.teleprompter.teleprompter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.teleprompter.teleprompter.dtos.JourneyMapper;
import com.teleprompter.teleprompter.entity.DeliveryRequest;
import com.teleprompter.teleprompter.entity.Journey;
import com.teleprompter.teleprompter.entity.Parcel;
import com.teleprompter.teleprompter.entity.User;
import com.teleprompter.teleprompter.enums.DeliveryRequestStatus;
import com.teleprompter.teleprompter.enums.JourneyStatus;
import com.teleprompter.teleprompter.enums.ParcelStatus;
import com.teleprompter.teleprompter.exception.BusinessRuleViolationException;
import com.teleprompter.teleprompter.exception.ForbiddenOperationException;
import com.teleprompter.teleprompter.exception.ResourceNotFoundException;
import com.teleprompter.teleprompter.repository.CityRepository;
import com.teleprompter.teleprompter.repository.DeliveryRequestRepository;
import com.teleprompter.teleprompter.repository.JourneyRepository;
import com.teleprompter.teleprompter.repository.UserRepository;

@ExtendWith(MockitoExtension.class) 
public class JourneyServiceTest {

	@Mock private JourneyRepository journeyRepository;
	
	@Mock private UserRepository userRepository;
	
	@Mock private CityRepository cityRepository;
	
	@Mock private JourneyMapper journeyMapper;
	
	@Mock private DeliveryRequestRepository deliveryRequestRepository;
	
	@InjectMocks JourneyService journeyService;
	
	
	@Test  
	void cancelJourney_whenCallerIsNotOwner_throwForbiddenAndLeaveJourneyPublished() {
		// Arrange 
		UUID ownerId = UUID.randomUUID();
		UUID strangerId = UUID.randomUUID();
		
		User traveler = new User(); 
		traveler.setId(ownerId);
		
		Journey journey = new Journey(); 
		journey.setId(1L);
		journey.setTraveler(traveler);
		journey.setStatus(JourneyStatus.PUBLISHED); // Meaningful check: must stay PUBLISHED
		
		when(journeyRepository.findById(1L)).thenReturn(Optional.of(journey));
		
		// Act 
		assertThrows(ForbiddenOperationException.class, () -> journeyService.cancelJourney(1L,strangerId));
		
		// Assert 
		assertEquals(JourneyStatus.PUBLISHED, journey.getStatus()); 
		
		
		verifyNoInteractions(deliveryRequestRepository, journeyMapper);
		
	}
	
	
	@Test  
	void cancelJourney_ownerCheckRunsBeforeStateCheck() {
		// Arrange 
		UUID ownerId = UUID.randomUUID();
		UUID strangerId = UUID.randomUUID();
		
		User traveler = new User(); 
		traveler.setId(ownerId);
		
		Journey journey = new Journey(); 
		journey.setId(1L);
		journey.setTraveler(traveler);
		journey.setStatus(JourneyStatus.CANCELLED); // Already cancelled, but stranger must get 403, not 422
		
		when(journeyRepository.findById(1L)).thenReturn(Optional.of(journey));
		
		// Act 
		assertThrows(ForbiddenOperationException.class, () -> journeyService.cancelJourney(1L,strangerId));
		
		// Assert
		assertEquals(JourneyStatus.CANCELLED, journey.getStatus()); 
		
		
		verifyNoInteractions(deliveryRequestRepository, journeyMapper);
		
	}
	
	@Test
	void cancelJourney_whenJourneyNotFound_throwResourceNotFound() {
		// Arrange
		UUID callerId = UUID.randomUUID();
		when(journeyRepository.findById(99L)).thenReturn(Optional.empty());
		
		// Act + Assert
		assertThrows(ResourceNotFoundException.class, () -> journeyService.cancelJourney(99L, callerId));
		
		verifyNoInteractions(deliveryRequestRepository, journeyMapper);
		
	}
	
	@Test
	void cancelJourney_whenAlreadyCancelled_throwsBusinessRuleViolationAndTouchesNoRequests() {
		// Arrange
		UUID ownerId = UUID.randomUUID();
		
		User traveler = new User();
		traveler.setId(ownerId);
		
		Journey journey = new Journey();
		journey.setId(1L);
		journey.setTraveler(traveler);
		journey.setStatus(JourneyStatus.CANCELLED);
		
		when(journeyRepository.findById(1L)).thenReturn(Optional.of(journey));
		
		assertThrows(BusinessRuleViolationException.class, () -> journeyService.cancelJourney(1L, ownerId));
		
		assertEquals(JourneyStatus.CANCELLED, journey.getStatus());
		
		verifyNoInteractions(deliveryRequestRepository, journeyMapper);
	}
	
//	--- The Cascade Test ---
	@Test
	void cancelJourney_whenPublishedWithMixedRequests_cancelsActiveOnesAndRestoresMatchedParcel() {
//		Arrange
		UUID ownerId = UUID.randomUUID();
		Journey journey = journeyOwnedBy(ownerId,JourneyStatus.PUBLISHED);
		
		Parcel pendingParcel = new Parcel();
		pendingParcel.setStatus(ParcelStatus.AWAITING_MATCH);
		DeliveryRequest pendingRequest = requestWith(DeliveryRequestStatus.PENDING,pendingParcel);
		
		
		Parcel matchedParcel = new Parcel();
		matchedParcel.setStatus(ParcelStatus.MATCHED);
		DeliveryRequest acceptedRequest = requestWith(DeliveryRequestStatus.ACCEPTED, matchedParcel);
		
		Parcel rejectedParcel = new Parcel();
		rejectedParcel.setStatus(ParcelStatus.AWAITING_MATCH);
		DeliveryRequest rejectedRequest = requestWith(DeliveryRequestStatus.REJECTED, rejectedParcel);
		
		when(journeyRepository.findById(1L)).thenReturn(Optional.of(journey));
		when(deliveryRequestRepository.findByJourneyId(1L))
											.thenReturn(List.of(pendingRequest,acceptedRequest,rejectedRequest));
		
//		Act
		journeyService.cancelJourney(1L, ownerId);
		
//		Assert
		assertEquals(JourneyStatus.CANCELLED,journey.getStatus());
		
		assertEquals(DeliveryRequestStatus.CANCELLED,pendingRequest.getStatus());
		assertNotNull(pendingRequest.getClosedAt());
		
		
		assertEquals(DeliveryRequestStatus.CANCELLED,acceptedRequest.getStatus());
		assertNotNull(acceptedRequest.getClosedAt());
		assertEquals(ParcelStatus.AWAITING_MATCH,matchedParcel.getStatus());
		
		assertEquals(DeliveryRequestStatus.REJECTED,rejectedRequest.getStatus());
		assertNull(rejectedRequest.getClosedAt());
		
	}
	
	@Test
	void completeJourney_whenActiveRequestExists_throwsBusinessRuleViolationAndStaysInProgress() {
		UUID ownerId = UUID.randomUUID();
		Journey journey = journeyOwnedBy(ownerId, JourneyStatus.IN_PROGRESS);
		
		when(journeyRepository.findById(1L)).thenReturn(Optional.of(journey));
		when(deliveryRequestRepository.existsByJourneyIdAndStatusIn(eq(1L), anyList()))
										.thenReturn(true);
		
		assertThrows(BusinessRuleViolationException.class, () -> journeyService.completeJourney(1L, ownerId));
		assertEquals(JourneyStatus.IN_PROGRESS,journey.getStatus());
		verifyNoInteractions(journeyMapper);
		
	}
	
//	--- Test Data Builders (Helpers)
	
	private Journey journeyOwnedBy(UUID owner, JourneyStatus status) {
		User traveler = new User();
		traveler.setId(owner);
		
		Journey journey = new Journey();
		journey.setId(1L);
		journey.setTraveler(traveler);
		journey.setStatus(status);
		return journey;
		
	}
	
	private DeliveryRequest requestWith(DeliveryRequestStatus status, Parcel parcel) {
		DeliveryRequest request = new DeliveryRequest();
		request.setStatus(status);
		request.setParcel(parcel);
		return request;
	}
	
	
}
