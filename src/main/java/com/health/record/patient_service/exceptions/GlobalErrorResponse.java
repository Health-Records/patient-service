package com.health.record.patient_service.exceptions;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GlobalErrorResponse {

  private LocalDateTime timestamp;

  private String code;

  private String message;

  private String path;
}
