package com.teleprompter.teleprompter.repository;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.teleprompter.teleprompter.entity.Parcel;

@Repository
public interface ParcelRepository extends JpaRepository<Parcel, Long> {

	@Override
	@EntityGraph(attributePaths = {"sender","sourceCity","destinationCity"})
	Page<Parcel> findAll(Pageable  pageable);
	
	
	@EntityGraph(attributePaths = {"sender", "sourceCity", "destinationCity"})
	Page<Parcel> findBySenderId(UUID senderId, Pageable pageable);
	
}
