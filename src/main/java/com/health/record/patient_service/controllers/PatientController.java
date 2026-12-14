package com.health.record.patient_service.controllers;

import com.health.record.patient_service.api.PatientApi;
import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.dto.PatientEmergencyContactRequest;
import com.health.record.patient_service.dto.PatientEmergencyContactResponse;
import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.dto.PatientUpdateRequest;
import com.health.record.patient_service.services.PatientService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Slf4j
public class PatientController implements PatientApi {

  private final PatientService patientService;

  @Override
  public ResponseEntity<PatientResponse> registerPatient(
      @Valid PatientRegistrationRequest patientRegistrationRequest) {

    log.debug("Patient Request : {}", patientRegistrationRequest);
    PatientResponse patientResponse = patientService.registerPatient(patientRegistrationRequest);
    return ResponseEntity.status(HttpStatus.CREATED).body(patientResponse);
  }

  @Override
  public ResponseEntity<PatientResponse> getMyPatientProfile() {
    PatientResponse patientResponse = patientService.getMyPatientProfile(getCurrentKeycloakUserId());
    return ResponseEntity.status(HttpStatus.OK).body(patientResponse);
  }

  @Override
  public ResponseEntity<PatientResponse> updateMyPatientProfile(@Valid PatientUpdateRequest patientUpdateRequest) {
    PatientResponse patientResponse =
        patientService.updateMyPatientProfile(getCurrentKeycloakUserId(), patientUpdateRequest);
    return ResponseEntity.status(HttpStatus.OK).body(patientResponse);
  }

  @Override
  public ResponseEntity<PatientAddressResponse> addMyAddress(@Valid PatientAddressRequest patientAddressRequest) {
    PatientAddressResponse patientAddressResponse =
        patientService.addMyAddress(getCurrentKeycloakUserId(), patientAddressRequest);
    return ResponseEntity.status(HttpStatus.CREATED).body(patientAddressResponse);
  }

  @Override
  public ResponseEntity<Void> setMyCurrentAddressSameAsPrimary() {
    patientService.setMyCurrentAddressSameAsPrimary(getCurrentKeycloakUserId());
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }

  @Override
  public ResponseEntity<PatientEmergencyContactResponse> addMyEmergencyContact(
      @Valid PatientEmergencyContactRequest patientEmergencyContactRequest) {
    PatientEmergencyContactResponse emergencyContactResponse =
        patientService.addMyEmergencyContact(getCurrentKeycloakUserId(), patientEmergencyContactRequest);
    return ResponseEntity.status(HttpStatus.CREATED).body(emergencyContactResponse);
  }

  @Override
  public ResponseEntity<Void> deleteMyEmergencyContact(UUID contactId) {
    patientService.deleteMyEmergencyContact(getCurrentKeycloakUserId(), contactId);
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }

  private String getCurrentKeycloakUserId() {
    Jwt jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    return jwt.getSubject();
  }
}
