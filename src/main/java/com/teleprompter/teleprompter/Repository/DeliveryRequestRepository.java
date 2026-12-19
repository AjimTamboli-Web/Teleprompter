package com.teleprompter.teleprompter.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.teleprompter.teleprompter.entity.DeliveryRequest;
import com.teleprompter.teleprompter.enums.DeliveryRequestStatus;

@Repository
public interface DeliveryRequestRepository extends JpaRepository<DeliveryRequest, Long> {

	
	boolean existsByParcelIdAndJourneyId(Long parcelId, Long journeyId); 
	
//	Fetching the parcel, the journey, and both cities associated with the journey together to avoid the N+1 problem.
	@EntityGraph(attributePaths = {"parcel","journey","journey.sourceCity","journey.destinationCity"})
	Page<DeliveryRequest> findByJourneyId(Long journeyId, Pageable pageable);


//	Derived Query using 'In' keyword to check active requests before journey completion.
	boolean existsByJourneyIdAndStatusIn(Long journeyId, List<DeliveryRequestStatus> statuses);

	List<DeliveryRequest> findByJourneyId(Long id);

	List<DeliveryRequest> findByParcelId(Long id);
	
	
	@EntityGraph(attributePaths = {"parcel", "parcel.sender", "journey", "journey.traveler", "journey.sourceCity", "journey.destinationCity"})
	@Query("""
				SELECT dr FROM DeliveryRequest dr
				WHERE dr.parcel.sender.id = :userId
				   OR dr.journey.traveler.id = :userId
				""")
	Page<DeliveryRequest> findAllByParticipantId(@Param("userId") UUID userId, Pageable pageable);

}
