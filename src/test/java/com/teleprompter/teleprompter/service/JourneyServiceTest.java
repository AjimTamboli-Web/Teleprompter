package com.teleprompter.teleprompter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.teleprompter.teleprompter.dtos.JourneyMapper;
import com.teleprompter.teleprompter.entity.Journey;
import com.teleprompter.teleprompter.entity.User;
import com.teleprompter.teleprompter.enums.JourneyStatus;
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
	
	
}
