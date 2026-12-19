package com.teleprompter.teleprompter.service;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teleprompter.teleprompter.dtos.CreateDeliveryRequest;
import com.teleprompter.teleprompter.dtos.DeliveryRequestMapper;
import com.teleprompter.teleprompter.dtos.DeliveryRequestResponse;
import com.teleprompter.teleprompter.entity.DeliveryRequest;
import com.teleprompter.teleprompter.entity.Journey;
import com.teleprompter.teleprompter.entity.Parcel;
import com.teleprompter.teleprompter.enums.DeliveryRequestStatus;
import com.teleprompter.teleprompter.enums.JourneyStatus;
import com.teleprompter.teleprompter.enums.ParcelStatus;
import com.teleprompter.teleprompter.exception.BusinessRuleViolationException;
import com.teleprompter.teleprompter.exception.DuplicateResourceException;
import com.teleprompter.teleprompter.exception.ForbiddenOperationException;
import com.teleprompter.teleprompter.exception.ResourceNotFoundException;
import com.teleprompter.teleprompter.repository.DeliveryRequestRepository;
import com.teleprompter.teleprompter.repository.JourneyRepository;
import com.teleprompter.teleprompter.repository.ParcelRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DeliveryRequestService {

//	private static final Logger log = LoggerFactory.getLogger(DeliveryRequestService.class);
	
	private final DeliveryRequestRepository deliveryRequestRepo;
	private final ParcelRepository parcelRepo;
	private final JourneyRepository journeyRepo;
	private final DeliveryRequestMapper deliveryMapper;
	
	public DeliveryRequestService(DeliveryRequestRepository deliveryRequestRepo, ParcelRepository parcelRepo,
			JourneyRepository journeyRepo, DeliveryRequestMapper mapper) {
		this.deliveryRequestRepo = deliveryRequestRepo;
		this.parcelRepo = parcelRepo;
		this.journeyRepo = journeyRepo;
		this.deliveryMapper = mapper;
	}

//	Ownership Helper Methods
	
	private void verifyParcelSender(Parcel parcel,UUID currentUserId) {
		if(!parcel.getSender().getId().equals(currentUserId)) {
			throw new ForbiddenOperationException("Only the parcel's sender can perform this action.");
		}
	}
	
	private void verifyJourneyTraveler(Journey journey,UUID currentUserId) {
		if(!journey.getTraveler().getId().equals(currentUserId)) {
			throw new ForbiddenOperationException("Only the journey's traveler can perform this action.");
		}
	}
	
	private void verifyRequestParticipant(DeliveryRequest request,UUID currentUserId) {
		UUID senderId =  request.getParcel().getSender().getId();
		UUID travelerId = request.getJourney().getTraveler().getId();
		if(!senderId.equals(currentUserId) && !travelerId.equals(currentUserId)) {
			throw new ForbiddenOperationException("You do not have permission to view this delivery request.");
		}
	}
	
	@Transactional
	public DeliveryRequestResponse createDeliveryRequest(UUID currentUserId,CreateDeliveryRequest request) {

		Parcel parcel = parcelRepo.findById(request.getParcelId())
				.orElseThrow(() -> new ResourceNotFoundException("Parcel", "id", request.getParcelId()));
		
//		Ownership check FIRST (before leaking parcel status or route details)
		verifyParcelSender(parcel, currentUserId);
		
		if (parcel.getStatus() != ParcelStatus.AWAITING_MATCH) {
			throw new BusinessRuleViolationException("Parcel must be in AWAITING_MATCH status.");
		}

		Journey journey = journeyRepo.findById(request.getJourneyId())
				.orElseThrow(() -> new ResourceNotFoundException("Journey", "id", request.getJourneyId()));
		
		if (journey.getStatus() != JourneyStatus.PUBLISHED) {
			throw new BusinessRuleViolationException("Journey must be in PUBLISHED status.");
		}

		if(journey.getDepartureTime().isBefore(LocalDateTime.now())) {
			throw new BusinessRuleViolationException("Cannot request a journey that has already departed.");
		}
		
		// Route match validation (Symmetrical validation using refactored fields!)
		if(!Objects.equals(parcel.getSourceCity().getId(), journey.getSourceCity().getId()) ||
			!Objects.equals(parcel.getDestinationCity().getId(), journey.getDestinationCity().getId())) {
			throw new BusinessRuleViolationException("Parcel route does not match journey route.");
		}
		
		if(parcel.getWeight().compareTo(journey.getAvailableWeightCapacity()) > 0) {
			throw new BusinessRuleViolationException("Parcel weight exceeds the journey's available capacity.");
		}
		
		if(Objects.equals(parcel.getSender().getId(), journey.getTraveler().getId())) {
			throw new BusinessRuleViolationException("Sender cannot request their own journey.");
		}
		

		if(deliveryRequestRepo.existsByParcelIdAndJourneyId(parcel.getId(), journey.getId())) {
			throw new DuplicateResourceException("Delivery","parcelId & journeyId", parcel.getId() + ":" + journey.getId());
		}
		
		// Mapping fields and copying addresses (since they are @NotBlank in DTO)
		DeliveryRequest deliveryRequest = new DeliveryRequest();
		
		deliveryRequest.setParcel(parcel);
		deliveryRequest.setJourney(journey);
		deliveryRequest.setPickupAddress(request.getPickupAddress());
		deliveryRequest.setDropAddress(request.getDropAddress());
		
//		Setting status explicitly for clear lifecycle visibility
		deliveryRequest.setStatus(DeliveryRequestStatus.PENDING);
		
		DeliveryRequest savedRequest = deliveryRequestRepo.saveAndFlush(deliveryRequest);
		log.info("Delivery request created with id: {}", savedRequest.getId());
		
		return deliveryMapper.toResponse(savedRequest);
	}

	@Transactional(readOnly = true) 
	public DeliveryRequestResponse getDeliveryRequestById(Long id,UUID currentUserId) { 
		
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		verifyRequestParticipant(request, currentUserId);
		
		return deliveryMapper.toResponse(request);
	}
	
	@Transactional
	public DeliveryRequestResponse acceptRequest(Long id,UUID currentUserId) {
		
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		verifyJourneyTraveler(request.getJourney(), currentUserId);
		
		if(!request.getStatus().canTransitionTo(DeliveryRequestStatus.ACCEPTED)) {
			throw new BusinessRuleViolationException("Cannot accept a request that is not PENDING.");
		}
		

		Journey journey = request.getJourney();
		Parcel parcel = request.getParcel();
		
		if(journey.getDepartureTime().isBefore(LocalDateTime.now())) {
			throw new BusinessRuleViolationException("Cannot accept a request for a journey that has already departed.");
		}
		
		if(journey.getStatus() != JourneyStatus.PUBLISHED) {
			throw new BusinessRuleViolationException("Traveler is no longer actively published.");
		}
		
		if(parcel.getStatus() != ParcelStatus.AWAITING_MATCH) {
			throw new BusinessRuleViolationException("Parcel has already been matched with another traveler.");
		}
		
		if(journey.getAvailableWeightCapacity().compareTo(parcel.getWeight()) < 0) {
			throw new BusinessRuleViolationException("The parcel weight exceeds the remaining capacity of the journey.");
		}
		
		
		// Effects
		request.setStatus(DeliveryRequestStatus.ACCEPTED);
		request.setAcceptedAt(LocalDateTime.now());
		
		parcel.setStatus(ParcelStatus.MATCHED);
		journey.setAvailableWeightCapacity(journey.getAvailableWeightCapacity().subtract(parcel.getWeight()));
		
		 // Flush before mapping to trigger version checks early		
		deliveryRequestRepo.flush();
		
		log.info("Delivery request accepted with id: {}", request.getId());
		
		return deliveryMapper.toResponse(request);

	}
	
	@Transactional
	public DeliveryRequestResponse rejectRequest(Long id, UUID currentUserId) {
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		verifyJourneyTraveler(request.getJourney(), currentUserId);
		
		if(!request.getStatus().canTransitionTo(DeliveryRequestStatus.REJECTED)) {
			throw new BusinessRuleViolationException("Can only reject a request that is currently PENDING.");
		}
		
		// State Transition
		request.setStatus(DeliveryRequestStatus.REJECTED);
		request.setClosedAt(LocalDateTime.now());
		
		deliveryRequestRepo.flush();   // Flush before mapping to trigger version checks early	
		
		log.info("Delivery request rejected with id: {}", request.getId());
		
		return deliveryMapper.toResponse(request);
	
	}
	
	@Transactional
	public DeliveryRequestResponse cancelRequest(Long id,UUID currentUserId) {
		
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		verifyParcelSender(request.getParcel(), currentUserId);
		
		DeliveryRequestStatus oldStatus = request.getStatus();
		if(!oldStatus.canTransitionTo(DeliveryRequestStatus.CANCELLED)) {
			throw new BusinessRuleViolationException("Cannot cancel a request that is already closed.");
		}
		
//		State Transition   (Effects)
		request.setStatus(DeliveryRequestStatus.CANCELLED);
		request.setClosedAt(LocalDateTime.now());
		
//		Special Business Rule: If the request was already accepted, restore the held capacity.
		if(oldStatus == DeliveryRequestStatus.ACCEPTED) {
			Journey journey = request.getJourney();
			Parcel parcel = request.getParcel();
			journey.setAvailableWeightCapacity(journey.getAvailableWeightCapacity().add(parcel.getWeight()));
			parcel.setStatus(ParcelStatus.AWAITING_MATCH);
		
		}
		
		deliveryRequestRepo.flush();    // Flush before mapping to trigger version checks early	
		
		log.info("Delivery request canceled with id: {}", request.getId());
		
		return deliveryMapper.toResponse(request);
		
	}
	
	@Transactional(readOnly = true)
	public Page<DeliveryRequestResponse> getListByJourney(Long journeyId,UUID currentUserId,Pageable pageable){
		
		Journey journey = journeyRepo.findById(journeyId)
				.orElseThrow(() -> new ResourceNotFoundException("Journey", "id", journeyId));

		
		verifyJourneyTraveler(journey, currentUserId);
		
		Page<DeliveryRequest> requestPage = deliveryRequestRepo.findByJourneyId(journeyId, pageable);
		
		// Map while maintaining a stable page shape
		return requestPage.map(deliveryMapper::toResponse);
	
	}
	
	@Transactional
	public DeliveryRequestResponse pickupRequest(Long id,UUID currentUserId) {
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		 verifyJourneyTraveler(request.getJourney(), currentUserId);
		
//		Rule: Journey must be IN_PROGRESS to pick up
		if(request.getJourney().getStatus() != JourneyStatus.IN_PROGRESS) {
			throw new BusinessRuleViolationException("Cannot pick up a parcel unless the journey is IN_PROGRESS.");
		}
		
//		State Machine Transition Check(Accepted -> Pick up)
		if(!request.getStatus().canTransitionTo(DeliveryRequestStatus.PICKED_UP)) {
			throw new BusinessRuleViolationException("Invalid status transition for pickup.");
		}
		
		// Effects
		request.setStatus(DeliveryRequestStatus.PICKED_UP);
		request.setPickedUpAt(LocalDateTime.now());
		// Parcel State Change
		request.getParcel().setStatus(ParcelStatus.IN_TRANSIT);
		
		// Enforce optimistic lock checking before mapping
		deliveryRequestRepo.flush();  
		
		return deliveryMapper.toResponse(request);
	}
	
	@Transactional
	public DeliveryRequestResponse transitRequest(Long id, UUID currentUserId) {
		
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		verifyJourneyTraveler(request.getJourney(), currentUserId);
		
		// State Machine Transition Check (PICKED_UP -> IN_TRANSIT)
		if(!request.getStatus().canTransitionTo(DeliveryRequestStatus.IN_TRANSIT)) {
			throw new BusinessRuleViolationException("Invalid status transition for in-transit");
		}
		
		
		request.setStatus(DeliveryRequestStatus.IN_TRANSIT);
		
		deliveryRequestRepo.flush();   // Enforce optimistic lock checking before mapping
		
		return deliveryMapper.toResponse(request);
	}
	
	
	@Transactional
	public DeliveryRequestResponse deliverRequest(Long id, UUID currentUserId) {
		
		DeliveryRequest request = deliveryRequestRepo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("DeliveryRequest","id",id));
		
		verifyJourneyTraveler(request.getJourney(), currentUserId);
		
		// State Machine Transition Check(IN_TRANSIT -> DELIVERED)
		if(!request.getStatus().canTransitionTo(DeliveryRequestStatus.DELIVERED)) {
			throw new BusinessRuleViolationException("Invalid status Transition for DELIVERED");
		}
		
		// Effects
		request.setStatus(DeliveryRequestStatus.DELIVERED);
		request.setDeliveredAt(LocalDateTime.now());
		request.setClosedAt(LocalDateTime.now());
		
		// Parcel marks as DELIVERED
		request.getParcel().setStatus(ParcelStatus.DELIVERED);
		
		deliveryRequestRepo.flush();       // Enforce optimistic lock checking before mapping
		
		return deliveryMapper.toResponse(request);
	}
	
	
	
		@Transactional(readOnly = true)
		public Page<DeliveryRequestResponse> getMyDeliveryRequests(UUID currentUserId, Pageable pageable) {
			Page<DeliveryRequest> requestPage = deliveryRequestRepo.findAllByParticipantId(currentUserId, pageable);
			return requestPage.map(deliveryMapper::toResponse);
		}

	
}

