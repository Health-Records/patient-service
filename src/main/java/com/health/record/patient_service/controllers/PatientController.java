package com.health.record.patient_service.controllers;

import com.health.record.patient_service.api.PatientApi;
import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.dto.PatientEmergencyContactRequest;
import com.health.record.patient_service.dto.PatientEmergencyContactResponse;
import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.services.PatientService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
  public ResponseEntity<PatientResponse> getPatient(UUID id) {

    PatientResponse patientResponse = patientService.getPatient(id);
    return ResponseEntity.status(HttpStatus.OK).body(patientResponse);
  }

  @Override
  public ResponseEntity<PatientAddressResponse> addAddress(@Valid PatientAddressRequest patientAddressRequest) {
    PatientAddressResponse patientAddressResponse = patientService.addAddress(patientAddressRequest);
    return ResponseEntity.status(HttpStatus.CREATED).body(patientAddressResponse);
  }

  @Override
  public ResponseEntity<Void> setCurrentAddressSameAsPrimary(UUID patientId) {
    patientService.setCurrentAddressSameAsPrimary(patientId);
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }

  @Override
  public ResponseEntity<PatientEmergencyContactResponse> addEmergencyContact(
      @Valid PatientEmergencyContactRequest patientEmergencyContactRequest) {
    PatientEmergencyContactResponse emergencyContactResponse =
        patientService.addEmergencyContact(patientEmergencyContactRequest);
    return ResponseEntity.status(HttpStatus.CREATED).body(emergencyContactResponse);
  }

  @Override
  public ResponseEntity<Void> deleteEmergencyContact(UUID id) {
    patientService.deleteEmergencyContact(id);
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }
}
