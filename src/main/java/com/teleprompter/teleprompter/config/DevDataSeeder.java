package com.teleprompter.teleprompter.config;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.teleprompter.teleprompter.entity.City;
import com.teleprompter.teleprompter.repository.CityRepository;

import lombok.extern.slf4j.Slf4j;

@Component
@Profile("dev")
@Slf4j
public class DevDataSeeder implements ApplicationRunner{

	final private CityRepository cityRepository;

	public DevDataSeeder(CityRepository cityRepository) {
		this.cityRepository = cityRepository;
	}
	
	
	@Override
	public void run(ApplicationArguments args) throws Exception {
		
		if (cityRepository.count() > 0) {
			log.info("DevDataSeeder: Cities already present, skipping seed.");
			return;
		}
		
		List<City> cities = List.of(
				buildCity("Pune", "Maharashtra"),
				buildCity("Mumbai", "Maharashtra"),
				buildCity("Bengaluru", "Karnataka"),
				buildCity("Delhi", "Delhi"),
				buildCity("Hyderabad", "Telangana"),
				buildCity("Chennai", "Tamil Nadu"),
				buildCity("Jaipur", "Rajasthan"),
				buildCity("Ahmedabad", "Gujarat")
		);
		
		cityRepository.saveAll(cities);
		log.info("DevDataSeeder: Seeded {} sample Indian cities for dev profile.", cities.size());
	}
	
	private City buildCity(String cityName, String state) {
		City city = new City();
		city.setCityName(cityName);
		city.setState(state);
		
		return city;
	}
	
	
	
}
