package org.cl.deviceservice.device.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.cl.deviceservice.common.api.PageResponse;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceState;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import java.util.UUID;

@Tag(name = "Devices", description = "Create and manage devices")
interface DeviceApi {

	@Operation(
			summary = "Fetch all devices",
			description = "Returns devices one page at a time. `page` is zero-based; `size` defaults to 20 and is capped "
					+ "at 100. Results are sorted newest first (`creationTime,desc`) unless `sort` is given, "
					+ "e.g. `sort=name,asc`. Sortable fields: `name`, `brand`, `state`, `creationTime`. "
					+ "Filter with `brand` (exact match, case-insensitive) and/or `state`; "
					+ "both filters can be combined.")
	@ApiResponse(responseCode = "200", description = "A page of devices")
	@ApiResponse(responseCode = "400", description = "Unsupported sort field, blank/too long brand or unknown state",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class),
					examples = @ExampleObject(value = """
							{
							  "type": "about:blank",
							  "title": "Bad Request",
							  "status": 400,
							  "detail": "Cannot sort by 'version'; allowed fields: name, brand, state, creationTime"
							}
							""")))
	@ApiResponse(responseCode = "500", description = "Unexpected error",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	PageResponse<DeviceResponse> list(
			@Parameter(description = "Filter by brand (exact match, case-insensitive)", example = "Apple")
			@Pattern(regexp = PatchDeviceRequest.NOT_BLANK, message = "must not be blank")
			@Size(max = Device.BRAND_MAX_LENGTH) String brand,
			@Parameter(description = "Filter by state", example = "AVAILABLE") DeviceState state,
			@ParameterObject Pageable pageable);

	@Operation(summary = "Fetch a single device")
	@ApiResponse(responseCode = "200", description = "Device found")
	@ApiResponse(responseCode = "400", description = "Invalid id (not a UUID)",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Device not found",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class),
					examples = @ExampleObject(value = """
							{
							  "type": "about:blank",
							  "title": "Device not found",
							  "status": 404,
							  "detail": "Device 3f1c2b8e-6a4d-4c1e-9f0a-1b2c3d4e5f60 not found"
							}
							""")))
	@ApiResponse(responseCode = "500", description = "Unexpected error",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	DeviceResponse get(@Parameter(description = "Device id") UUID id);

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
	DeviceResponse create(@Valid CreateDeviceRequest request);

	@Operation(
			summary = "Fully update a device",
			description = "Replaces the device's name, brand and state; all three are required. "
					+ "Name and brand cannot change while the device is `IN_USE` (checked against the current state, "
					+ "so a device cannot be released and renamed in the same request). "
					+ "`creationTime` cannot be updated and is rejected if sent.")
	@ApiResponse(responseCode = "200", description = "Device updated")
	@ApiResponse(responseCode = "400", description = "Invalid request (validation error, creationTime sent, invalid id or malformed JSON)",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class),
					examples = @ExampleObject(value = """
							{
							  "type": "about:blank",
							  "title": "Validation failed",
							  "status": 400,
							  "detail": "One or more fields are invalid",
							  "errors": { "creationTime": "cannot be updated" }
							}
							""")))
	@ApiResponse(responseCode = "404", description = "Device not found",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "Name or brand change while the device is IN_USE",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class),
					examples = @ExampleObject(value = """
							{
							  "type": "about:blank",
							  "title": "Device is in use",
							  "status": 409,
							  "detail": "Device 3f1c2b8e-6a4d-4c1e-9f0a-1b2c3d4e5f60 is in use; changing name or brand is not allowed"
							}
							""")))
	@ApiResponse(responseCode = "500", description = "Unexpected error",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	DeviceResponse update(@Parameter(description = "Device id") UUID id, @Valid UpdateDeviceRequest request);

	@Operation(
			summary = "Partially update a device",
			description = "JSON Merge Patch (RFC 7396) style update: only the fields present in the body are changed. "
					+ "Accepts `application/json` and `application/merge-patch+json`. "
					+ "Fields cannot be set to `null`: omit a field to keep its value. "
					+ "Name and brand cannot change while the device is `IN_USE` (checked against the current state). "
					+ "`creationTime` cannot be updated and is rejected if sent.")
	@ApiResponse(responseCode = "200", description = "Device updated")
	@ApiResponse(responseCode = "400", description = "Invalid request (null, blank or too long value, unknown state, creationTime sent, invalid id or malformed JSON)",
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
	@ApiResponse(responseCode = "404", description = "Device not found",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "Name or brand change while the device is IN_USE, or concurrent modification",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "415", description = "Unsupported content type",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "500", description = "Unexpected error",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	DeviceResponse patch(@Parameter(description = "Device id") UUID id, @Valid PatchDeviceRequest request);

	@Operation(
			summary = "Delete a device",
			description = "Deletes the device. Devices that are `IN_USE` cannot be deleted; release them first "
					+ "(e.g. PATCH the state to `AVAILABLE`).")
	@ApiResponse(responseCode = "204", description = "Device deleted")
	@ApiResponse(responseCode = "400", description = "Invalid id (not a UUID)",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Device not found",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "Device is IN_USE, or was modified concurrently",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class),
					examples = @ExampleObject(value = """
							{
							  "type": "about:blank",
							  "title": "Device is in use",
							  "status": 409,
							  "detail": "Device 3f1c2b8e-6a4d-4c1e-9f0a-1b2c3d4e5f60 is in use; deletion is not allowed"
							}
							""")))
	@ApiResponse(responseCode = "500", description = "Unexpected error",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	void delete(@Parameter(description = "Device id") UUID id);
}
