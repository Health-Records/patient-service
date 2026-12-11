package com.health.record.patient_service.exceptions;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.http.HttpStatus;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BusinessException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  private HttpStatus httpStatus;
  private String code;
  private String message;

  public BusinessException(String code, String message) {
    this.httpStatus = null;
    this.code = code;
    this.message = message;
  }
}
