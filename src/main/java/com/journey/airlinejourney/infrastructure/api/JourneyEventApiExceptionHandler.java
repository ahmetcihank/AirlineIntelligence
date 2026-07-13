package com.journey.airlinejourney.infrastructure.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class JourneyEventApiExceptionHandler {

	@ExceptionHandler(IllegalArgumentException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	JourneyEventProcessingResponse handleValidationFailure() {
		return JourneyEventProcessingResponse.failedValidation();
	}
}
