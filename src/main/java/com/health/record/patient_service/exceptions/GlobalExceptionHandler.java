package com.health.record.patient_service.exceptions;

import com.health.record.patient_service.enums.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<GlobalErrorResponse> handleBusinessException(
      BusinessException exception, HttpServletRequest request) {
    log.warn("Business exception: code={}, message={}", exception.getCode(), exception.getMessage());
    HttpStatus status = exception.getHttpStatus() != null ? exception.getHttpStatus() : HttpStatus.BAD_REQUEST;
    return buildResponse(status, exception.getCode(), exception.getMessage(), request);
  }

  @ExceptionHandler(AdapterException.class)
  public ResponseEntity<GlobalErrorResponse> handleAdapterException(
      AdapterException exception, HttpServletRequest request) {
    log.error("Adapter exception: code={}, message={}", exception.getCode(), exception.getMessage());
    HttpStatus status = exception.getHttpStatus() != null ? exception.getHttpStatus() : HttpStatus.BAD_GATEWAY;
    return buildResponse(status, exception.getCode(), exception.getMessage(), request);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<GlobalErrorResponse> handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception, HttpServletRequest request) {
    String details = exception.getBindingResult().getFieldErrors().stream()
        .map(error -> error.getField() + ": " + error.getDefaultMessage())
        .collect(Collectors.joining(", "));
    log.warn("Validation failed: {}", details);
    return buildErrorResponse(ErrorCode.INVALID_REQUEST, details, request);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<GlobalErrorResponse> handleConstraintViolation(
      ConstraintViolationException exception, HttpServletRequest request) {
    String details = exception.getConstraintViolations().stream()
        .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
        .collect(Collectors.joining(", "));
    log.warn("Constraint violation: {}", details);
    return buildErrorResponse(ErrorCode.INVALID_REQUEST, details, request);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<GlobalErrorResponse> handleHttpMessageNotReadable(
      HttpMessageNotReadableException exception, HttpServletRequest request) {
    log.warn("Invalid JSON request: {}", exception.getMessage());
    return buildErrorResponse(ErrorCode.INVALID_JSON_FORMAT, request);
  }

  @ExceptionHandler(MissingServletRequestParameterException.class)
  public ResponseEntity<GlobalErrorResponse> handleMissingParameter(
      MissingServletRequestParameterException exception, HttpServletRequest request) {
    String details = "Missing required parameter: " + exception.getParameterName();
    log.warn(details);
    return buildErrorResponse(ErrorCode.INVALID_REQUEST, details, request);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<GlobalErrorResponse> handleTypeMismatch(
      MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
    String requiredType = exception.getRequiredType() != null
        ? exception.getRequiredType().getSimpleName()
        : "unknown";
    String details = "Invalid value '"
        + exception.getValue()
        + "' for parameter '"
        + exception.getName()
        + "', expected "
        + requiredType;
    log.warn(details);
    return buildErrorResponse(ErrorCode.INVALID_REQUEST, details, request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<GlobalErrorResponse> handleGenericException(Exception exception, HttpServletRequest request) {
    log.error("Unexpected error while processing request", exception);
    return buildErrorResponse(ErrorCode.INTERNAL_SERVER_ERROR, request);
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<GlobalErrorResponse> handleDataIntegrityViolation(
      DataIntegrityViolationException exception, HttpServletRequest request) {
    log.warn(
        "Data integrity violation: {}", exception.getMostSpecificCause().getMessage());
    return buildResponse(
        HttpStatus.CONFLICT,
        ErrorCode.PATIENT_ALREADY_EXISTS.getCode(),
        ErrorCode.PATIENT_ALREADY_EXISTS.getMessage(),
        request);
  }

  @ExceptionHandler(IllegalStateException.class)
  public ResponseEntity<GlobalErrorResponse> handleIllegalStateException(
      IllegalStateException illegalStateException, HttpServletRequest request) {
    log.warn("Illegal state: {}", illegalStateException.getMessage());
    return buildResponse(
        HttpStatus.CONFLICT, ErrorCode.INVALID_REQUEST.getCode(), illegalStateException.getMessage(), request);
  }

  private ResponseEntity<GlobalErrorResponse> buildErrorResponse(ErrorCode errorCode, HttpServletRequest request) {
    return buildResponse(HttpStatus.BAD_REQUEST, errorCode.getCode(), errorCode.getMessage(), request);
  }

  private ResponseEntity<GlobalErrorResponse> buildErrorResponse(
      ErrorCode errorCode, String message, HttpServletRequest request) {
    HttpStatus status = errorCode == ErrorCode.INTERNAL_SERVER_ERROR
        ? HttpStatus.INTERNAL_SERVER_ERROR
        : HttpStatus.BAD_REQUEST;
    return buildResponse(status, errorCode.getCode(), message, request);
  }

  private ResponseEntity<GlobalErrorResponse> buildResponse(
      HttpStatus status, String code, String message, HttpServletRequest request) {
    GlobalErrorResponse response = GlobalErrorResponse.builder()
        .timestamp(LocalDateTime.now())
        .code(code)
        .message(message)
        .path(request.getRequestURI())
        .build();
    return ResponseEntity.status(status).body(response);
  }
}
