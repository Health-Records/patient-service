package com.health.record.patient_service.services;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.entities.Patient;
import com.health.record.patient_service.entities.PatientAddress;
import com.health.record.patient_service.entities.PatientEmergencyContact;
import com.health.record.patient_service.enums.ErrorCode;
import com.health.record.patient_service.mappers.PatientAddressMapper;
import com.health.record.patient_service.mappers.PatientMapper;
import com.health.record.patient_service.repository.PatientAddressRepository;
import com.health.record.patient_service.repository.PatientEmergencyContactRepository;
import com.health.record.patient_service.repository.PatientRepository;
import com.health.record.patient_service.utils.PatientNumberGenerator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class PatientService {

  private final PatientRepository patientRepository;
  private final PatientAddressRepository patientAddressRepository;
  private final PatientEmergencyContactRepository patientEmergencyContactRepository;
  private final PatientAddressMapper patientAddressMapper;

  private final PatientMapper patientMapper;

  private final KeycloakAdminService keycloakAdminService;
  private final PatientNumberGenerator patientNumberGenerator;
  private final TransactionTemplate transactionTemplate;

  public PatientResponse registerPatient(PatientRegistrationRequest patientRegistrationRequest) {

    validateRegistration(patientRegistrationRequest);

    String keycloakUserId = createKeycloakUser(patientRegistrationRequest);

    Patient savedPatient;
    try {
      assignPatientRole(keycloakUserId);

      savedPatient = persistPatient(patientRegistrationRequest, keycloakUserId);

    } catch (RuntimeException exception) {
      compensateKeycloakUser(keycloakUserId, exception);
      throw exception;
    }

    return patientMapper.mapPatientEntityToPatientResponse(savedPatient, List.of(), List.of());
  }

  // Validate duplicate email
  private void validateRegistration(PatientRegistrationRequest request) {

    if (patientRepository.findByEmail(request.getEmail()).isPresent()) {
      throw new IllegalStateException("A patient with this email already exists");
    }
  }

  // Create Keycloak identity
  private String createKeycloakUser(PatientRegistrationRequest request) {

    return keycloakAdminService.createUser(
        request.getEmail(), request.getFirstName(), request.getLastName(), request.getPassword());
  }

  // Assign PATIENT role
  private void assignPatientRole(String keycloakUserId) {

    keycloakAdminService.assignPatientRole(keycloakUserId);
  }

  // Persist patient information
  private Patient persistPatient(PatientRegistrationRequest request, String keycloakUserId) {

    return transactionTemplate.execute(status -> {
      Patient patient = patientMapper.mapPatientRegistrationRequestToPatientEntity(request);

      patient.setKeycloakUserId(keycloakUserId);
      patient.setPatientNumber(generateUniquePatientNumber());

      return patientRepository.save(patient);
    });
  }

  // Generate a unique patient number
  private String generateUniquePatientNumber() {

    String patientNumber;

    do {
      patientNumber = patientNumberGenerator.generate();
    } while (patientRepository.findByPatientNumber(patientNumber).isPresent());

    return patientNumber;
  }

  // Compensation if registration fails
  private void compensateKeycloakUser(String keycloakUserId, RuntimeException originalException) {

    try {
      keycloakAdminService.deleteUser(keycloakUserId);

    } catch (RuntimeException compensationException) {

      originalException.addSuppressed(compensationException);
    }
  }

  private Patient findPatientById(UUID patientId) {

    return patientRepository
        .findByIdAndIsDeletedFalse(patientId)
        .orElseThrow(() -> ErrorCode.RECORD_NOT_FOUND.asBusinessException(HttpStatus.NOT_FOUND));
  }

  private List<PatientAddress> findPatientAddressByPatientId(UUID patientId) {
    return patientAddressRepository.findByPatientIdAndIsDeletedFalse(patientId);
  }

  private List<PatientEmergencyContact> findEmergencyContactsByPatientId(UUID patientId) {
    return patientEmergencyContactRepository.findByPatientIdAndIsDeletedFalse(patientId);
  }

  @Transactional(readOnly = true)
  public PatientResponse getPatient(UUID patientId) {

    Patient patient = findPatientById(patientId);
    List<PatientAddress> patientAddresses = findPatientAddressByPatientId(patientId);
    List<PatientEmergencyContact> patientEmergencyContacts = findEmergencyContactsByPatientId(patientId);

    return patientMapper.mapPatientEntityToPatientResponse(patient, patientAddresses, patientEmergencyContacts);
  }

  public PatientAddressResponse addAddress(PatientAddressRequest patientAddressRequest) {

    findPatientById(patientAddressRequest.getPatientId());

    List<PatientAddress> existingAddresses =
        patientAddressRepository.findByPatientIdAndIsDeletedFalse(patientAddressRequest.getPatientId());

    if (Boolean.TRUE.equals(patientAddressRequest.getIsPrimary())
        && existingAddresses.stream().anyMatch(PatientAddress::isPrimary)) {
      throw new IllegalStateException("Patient already has a primary address");
    }

    if (Boolean.TRUE.equals(patientAddressRequest.getIsCurrent())
        && existingAddresses.stream().anyMatch(PatientAddress::isCurrent)) {
      throw new IllegalStateException("Patient already has a current address");
    }

    PatientAddress patientAddress =
        patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest);

    PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);

    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
  }
}
