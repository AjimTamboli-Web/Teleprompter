package com.teleprompter.teleprompter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI peerParcelOpenApi() {
		final String securitySchemeName = "bearerAuth";
		
		return new OpenAPI()
					.info(new Info()
									.title("Peer-to-Peer Parcel Delivery API")
									.version("1.0")
									.description("REST API connecting travelers with senders for intercity parcel delivery."))
					.components(new Components()
									 .addSecuritySchemes(securitySchemeName, 
											 					new SecurityScheme()
											 									 .name(securitySchemeName)
											 									 .type(SecurityScheme.Type.HTTP)
											 									 .scheme("bearer")
											 									 .bearerFormat("JWT")))
					.addSecurityItem(new SecurityRequirement().addList(securitySchemeName));
									
	}
	
}
