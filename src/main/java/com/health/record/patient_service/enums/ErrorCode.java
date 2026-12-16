package com.health.record.patient_service.enums;

import com.health.record.patient_service.exceptions.AdapterException;
import com.health.record.patient_service.exceptions.BusinessException;
import com.health.record.patient_service.exceptions.GlobalErrorResponse;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;

public enum ErrorCode {

  // 0000 Series – Generic/Validation Errors
  INVALID_REQUEST("PAT-0001", "Invalid request. Details: %s"),
  INTERNAL_SERVER_ERROR("PAT-0002", "Could not complete the request. Please try again after some time."),
  RECORD_NOT_FOUND("PAT-0003", "Record not found!"),
  INVALID_JSON_FORMAT("PAT-0004", "Invalid JSON format"),
  PRIMARY_AND_CURRENT_ADDRESS_SAME(
      "PAT-0005",
      "Current address matches the primary address. Please select 'Same as Primary Address' instead."),
  EMERGENCY_CONTACT_EXISTS("PAT-0006", "Emergency contact number already exists"),
  PATIENT_NOT_FOUND("PAT-0007", "Patient not found"),
  EMERGENCY_CONTACT_NOT_FOUND("PAT-0008", "Emergency contact not found"),
  PATIENT_ALREADY_EXISTS("PAT-0009", "A patient with this email already exists"),
  ACCEPT_TERM("PAT-0010", "Accept terms & conditions"),
  ACCESS_DENIED("PAT-0011", "Access denied");

  private String code;
  private String message;

  ErrorCode(String code, String message) {
    this.code = code;
    this.message = message;
  }

  public String getCode() {
    return code;
  }

  public String getMessage() {
    return message;
  }

  public GlobalErrorResponse toGlobalErrorResponse(String path) {
    return GlobalErrorResponse.builder()
        .path(path)
        .timestamp(LocalDateTime.now())
        .code(this.getCode())
        .message(this.getMessage())
        .build();
  }

  public GlobalErrorResponse toGlobalErrorResponse(String path, String message) {
    return GlobalErrorResponse.builder()
        .path(path)
        .timestamp(LocalDateTime.now())
        .code(this.getCode())
        .message(message)
        .build();
  }

  public BusinessException asBusinessException() {
    return new BusinessException(code, message);
  }

  public BusinessException asBusinessException(HttpStatus httpStatus) {
    return new BusinessException(httpStatus, code, message);
  }

  public AdapterException asAdapterException() {
    return new AdapterException(code, message);
  }
}
