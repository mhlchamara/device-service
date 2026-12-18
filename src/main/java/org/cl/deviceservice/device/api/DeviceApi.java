package org.cl.deviceservice.device.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

@Tag(name = "Devices", description = "Create and manage devices")
interface DeviceApi {

	@Operation(
			summary = "Create a device",
			description = "Creates a device. `state` is optional and defaults to `AVAILABLE`. "
					+ "The id and creation time are assigned by the server and returned in the body; "
					+ "no `Location` header is sent.")
	@ApiResponse(responseCode = "201", description = "Device created")
	@ApiResponse(responseCode = "400", description = "Invalid request (validation error, unknown state or malformed JSON)",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class),
					examples = @ExampleObject(value = """
							{
							  "type": "about:blank",
							  "title": "Validation failed",
							  "status": 400,
							  "detail": "One or more fields are invalid",
							  "errors": { "name": "must not be blank" }
							}
							""")))
	@ApiResponse(responseCode = "500", description = "Unexpected error",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	DeviceResponse create(CreateDeviceRequest request);
}
