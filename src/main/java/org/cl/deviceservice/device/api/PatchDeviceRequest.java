package org.cl.deviceservice.device.api;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceState;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "PatchDeviceRequest",
		description = "Partial update: only the fields present are changed, omitted fields keep their value")
public class PatchDeviceRequest {

	static final String NOT_BLANK = ".*\\S.*";

	@Schema(description = "New name; cannot change while the device is IN_USE", example = "iPhone 17 Pro")
	@JsonSetter(nulls = Nulls.FAIL)
	@Pattern(regexp = NOT_BLANK, message = "must not be blank")
	@Size(max = Device.NAME_MAX_LENGTH)
	private String name;

	@Schema(description = "New brand; cannot change while the device is IN_USE", example = "Apple")
	@JsonSetter(nulls = Nulls.FAIL)
	@Pattern(regexp = NOT_BLANK, message = "must not be blank")
	@Size(max = Device.BRAND_MAX_LENGTH)
	private String brand;

	@Schema(description = "New state", example = "INACTIVE")
	@JsonSetter(nulls = Nulls.FAIL)
	private DeviceState state;

	@Schema(hidden = true)
	@Null(message = "cannot be updated")
	private Instant creationTime;
}
