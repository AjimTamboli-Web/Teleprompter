package com.teleprompter.teleprompter.controller;

	import java.util.List;

	import org.springframework.data.domain.Sort;
	import org.springframework.http.ResponseEntity;
	import org.springframework.web.bind.annotation.GetMapping;
	import org.springframework.web.bind.annotation.RequestMapping;
	import org.springframework.web.bind.annotation.RestController;

	import com.teleprompter.teleprompter.dtos.CitySummaryResponse;
	import com.teleprompter.teleprompter.repository.CityRepository;

	import io.swagger.v3.oas.annotations.Operation;
	import io.swagger.v3.oas.annotations.security.SecurityRequirements;
	import io.swagger.v3.oas.annotations.tags.Tag;

	@Tag(name = "Cities", description = "Reference city list for journey and parcel routes")
	@RestController
	@RequestMapping("/api/cities")
	public class CityController {

		private final CityRepository cityRepository;

		public CityController(CityRepository cityRepository) {
			this.cityRepository = cityRepository;
		}

		@SecurityRequirements
		@Operation(summary = "List all supported cities ordered alphabetically")
		@GetMapping
		public ResponseEntity<List<CitySummaryResponse>> getAllCities() {
			List<CitySummaryResponse> cities = cityRepository.findAll(Sort.by("cityName").ascending())
					.stream()
					.map(city -> {
						CitySummaryResponse dto = new CitySummaryResponse();
						dto.setId(city.getId());
						dto.setCityName(city.getCityName());
						dto.setState(city.getState());
						return dto;
					})
					.toList();

			return ResponseEntity.ok(cities);
		}
	}

