package org.cl.deviceservice.common.api;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.InvalidNullException;

import java.util.LinkedHashMap;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(
			MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

		Map<String, String> errors = new LinkedHashMap<>();
		for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
			errors.putIfAbsent(fieldError.getField(),
					Objects.requireNonNullElse(fieldError.getDefaultMessage(), "is invalid"));
		}

		log.debug("Request validation failed: {}", errors);

		ProblemDetail problem = ex.getBody();
		problem.setTitle("Validation failed");
		problem.setDetail("One or more fields are invalid");
		problem.setProperty("errors", errors);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(
			HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

		Map<String, String> errors = new LinkedHashMap<>();
		for (ParameterValidationResult result : ex.getParameterValidationResults()) {
			String parameter = Objects.requireNonNullElse(result.getMethodParameter().getParameterName(), "parameter");
			result.getResolvableErrors().stream().findFirst().ifPresent(error -> errors.putIfAbsent(parameter,
					Objects.requireNonNullElse(error.getDefaultMessage(), "is invalid")));
		}

		log.debug("Request parameter validation failed: {}", errors);

		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "One or more parameters are invalid");
		problem.setTitle("Validation failed");
		problem.setProperty("errors", errors);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(
			TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

		String parameter = Objects.requireNonNullElse(ex.getPropertyName(), "parameter");
		Class<?> requiredType = ex.getRequiredType();
		String message = requiredType != null && requiredType.isEnum()
				? "must be one of " + Arrays.stream(requiredType.getEnumConstants())
						.map(Object::toString).collect(Collectors.joining(", "))
				: "has an invalid value";
		log.debug("Request parameter '{}' has an invalid value: {}", parameter, ex.getValue());

		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "One or more parameters are invalid");
		problem.setTitle("Validation failed");
		problem.setProperty("errors", Map.of(parameter, message));
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(
			HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

		if (ex.getMostSpecificCause() instanceof InvalidNullException nullException && !nullException.getPath().isEmpty()) {
			String field = nullException.getPath().getLast().getPropertyName();
			log.debug("Rejected explicit null for field '{}'", field);

			ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "One or more fields are invalid");
			problem.setTitle("Validation failed");
			problem.setProperty("errors", Map.of(field, "must not be null"));
			return handleExceptionInternal(ex, problem, headers, status, request);
		}
		return super.handleHttpMessageNotReadable(ex, headers, status, request);
	}

	@ExceptionHandler(Exception.class)
	ProblemDetail handleUnexpected(Exception ex) {
		log.error("Unexpected error while processing request", ex);
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(
				HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
		problem.setTitle("Internal server error");
		return problem;
	}
}
