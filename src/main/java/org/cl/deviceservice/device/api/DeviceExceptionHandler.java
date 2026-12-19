package org.cl.deviceservice.device.api;

import lombok.extern.slf4j.Slf4j;
import org.cl.deviceservice.device.exception.DeviceInUseException;
import org.cl.deviceservice.device.exception.DeviceNotFoundException;
import org.cl.deviceservice.device.exception.InvalidDeviceException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice(basePackageClasses = DeviceController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class DeviceExceptionHandler {

	@ExceptionHandler(DeviceNotFoundException.class)
	ProblemDetail handleNotFound(DeviceNotFoundException ex) {
		log.debug(ex.getMessage());
		return problem(HttpStatus.NOT_FOUND, "Device not found", ex);
	}

	@ExceptionHandler(DeviceInUseException.class)
	ProblemDetail handleInUse(DeviceInUseException ex) {
		log.debug(ex.getMessage());
		return problem(HttpStatus.CONFLICT, "Device is in use", ex);
	}

	@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
	ProblemDetail handleConcurrentModification(ObjectOptimisticLockingFailureException ex) {
		log.debug("Concurrent modification: {}", ex.getMessage());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"The device was modified by another request; reload it and try again");
		problem.setTitle("Concurrent modification");
		return problem;
	}

	@ExceptionHandler(InvalidDeviceException.class)
	ProblemDetail handleInvalid(InvalidDeviceException ex) {
		log.debug(ex.getMessage());
		return problem(HttpStatus.BAD_REQUEST, "Invalid device", ex);
	}

	private static ProblemDetail problem(HttpStatus status, String title, RuntimeException ex) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
		problem.setTitle(title);
		return problem;
	}
}
