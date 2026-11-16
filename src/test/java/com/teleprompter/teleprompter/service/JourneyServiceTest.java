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
import com.teleprompter.teleprompter.exception.ForbiddenOperationException;
import com.teleprompter.teleprompter.repository.CityRepository;
import com.teleprompter.teleprompter.repository.DeliveryRequestRepository;
import com.teleprompter.teleprompter.repository.JourneyRepository;
import com.teleprompter.teleprompter.repository.UserRepository;

@ExtendWith(MockitoExtension.class)   // it tells JUnit to let Mockito prepare the test.
public class JourneyServiceTest {

	// all @Mock fields created a dummy(fake) object cause we want to check if-else logic in journeyService
	@Mock private JourneyRepository journeyRepository;
	
	@Mock private UserRepository userRepository;
	
	@Mock private CityRepository cityRepository;
	
	@Mock private JourneyMapper journeyMapper;
	
	@Mock private DeliveryRequestRepository deliveryRequestRepository;
	
	// creating JourneyService object and inject all @mock object into journeyService constructor
	@InjectMocks JourneyService journeyService;
	
	// Every good test runs in three part - Arrange(setup), Act(action), Assert(checking)
	
	@Test  // creating dummy method for testing and doen't affect each other
	void cancel_Journey_whenCallerIsNotOwner_throwForbiddenAndChangesNothing() {
		// Arrange
		UUID ownerId = UUID.randomUUID();
		UUID strangerId = UUID.randomUUID();
		
		User traveler = new User(); // create a real user object and set his as a OwnerId
		traveler.setId(ownerId);
		
		Journey journey = new Journey(); // creating a real object with set id, traveler and status
		journey.setId(1L);
		journey.setTraveler(traveler);
		journey.setStatus(JourneyStatus.CANCELLED);
		
		when(journeyRepository.findById(1L)).thenReturn(Optional.of(journey)); //teaches a fake what to answer.
		
		// Act - checks that code fails correctly.  run real method 
		assertThrows(ForbiddenOperationException.class, () -> journeyService.cancelJourney(1L,strangerId));
		
		// Assert - check that something did not happen.
		// Checked the journey status; it’s still the same as before—it hasn’t changed.
		assertEquals(JourneyStatus.CANCELLED, journey.getStatus()); 
		
		// check - Did journeyService call DelivereryRequestRepository even once during the entire test?
		verifyNoInteractions(deliveryRequestRepository);
		
	}
	
}
