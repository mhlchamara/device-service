package org.cl.deviceservice.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

	@Bean
	OpenAPI deviceServiceOpenApi() {
		return new OpenAPI()
				.servers(List.of(new Server().url("/").description("Current host")))
				.info(new Info()
				.title("Device Service API")
				.version("v1")
				.description("""
						REST API for creating and managing device resources.

						Domain rules:
						- Creation time is set by the server and cannot be updated.
						- Name and brand cannot be updated while a device is IN_USE.
						- Devices that are IN_USE cannot be deleted.

						Errors are returned as RFC 9457 Problem Details (application/problem+json).
						"""));
	}
}
