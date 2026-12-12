package com.health.record.patient_service.services;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.entities.Patient;
import com.health.record.patient_service.entities.PatientAddress;
import com.health.record.patient_service.entities.PatientEmergencyContact;
import com.health.record.patient_service.enums.ErrorCode;
import com.health.record.patient_service.exceptions.BusinessException;
import com.health.record.patient_service.mappers.PatientAddressMapper;
import com.health.record.patient_service.mappers.PatientMapper;
import com.health.record.patient_service.repository.PatientAddressRepository;
import com.health.record.patient_service.repository.PatientEmergencyContactRepository;
import com.health.record.patient_service.repository.PatientRepository;
import com.health.record.patient_service.utils.PatientNumberGenerator;
import java.util.List;
import java.util.Objects;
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

  private PatientAddressResponse createUpdatePrimaryAddress(PatientAddressRequest patientAddressRequest) {

    PatientAddress patientAddress = patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientAddressRequest.getPatientId())
        .map(existingPatientAddress -> {
          return patientAddressMapper.mapExsitingPatientAddressWithPatientAddressRequest(
              existingPatientAddress, patientAddressRequest);
        })
        .orElseGet(() -> {
          return patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest);
        });

    PatientAddress savePatienAddress = patientAddressRepository.save(patientAddress);
    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savePatienAddress);
  }

  private boolean checkCurrentAddressSameAsPrimaryAddress(
      PatientAddress existingPatientAddress, PatientAddressRequest patientAddressRequest) {
    return Objects.equals(existingPatientAddress.getPatientId(), patientAddressRequest.getPatientId())
        && Objects.equals(existingPatientAddress.getIsPrimary(), patientAddressRequest.getIsPrimary())
        && Objects.equals(existingPatientAddress.getIsCurrent(), patientAddressRequest.getIsCurrent())
        && Objects.equals(existingPatientAddress.getAddressLine1(), patientAddressRequest.getAddressLine1())
        && Objects.equals(existingPatientAddress.getAddressLine2(), patientAddressRequest.getAddressLine2())
        && Objects.equals(existingPatientAddress.getCity(), patientAddressRequest.getCity())
        && Objects.equals(existingPatientAddress.getState(), patientAddressRequest.getState())
        && Objects.equals(existingPatientAddress.getPostalCode(), patientAddressRequest.getPostalCode())
        && Objects.equals(existingPatientAddress.getCountry(), patientAddressRequest.getCountry());
  }

  private PatientAddressResponse createUpdateCurrentAddress(PatientAddressRequest patientAddressRequest) {

    PatientAddress patientAddress = patientAddressRepository
        .findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(patientAddressRequest.getPatientId())
        .map(existingPatientAddress -> {
          if (checkCurrentAddressSameAsPrimaryAddress(existingPatientAddress, patientAddressRequest)) {
            throw ErrorCode.PRIMARY_AND_CURRENT_ADDRESS_SAME.asBusinessException(HttpStatus.CONFLICT);
          }
          return patientAddressMapper.mapExsitingPatientAddressWithPatientAddressRequest(
              existingPatientAddress, patientAddressRequest);
        })
        .orElseGet(() -> {
          return patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest);
        });
    PatientAddress savPatientAddress = patientAddressRepository.save(patientAddress);
    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savPatientAddress);
  }

  private PatientAddressResponse createAndUpdateAddress(PatientAddressRequest patientAddressRequest) {

    if (Boolean.TRUE.equals(patientAddressRequest.getIsPrimary())) {
      return createUpdatePrimaryAddress(patientAddressRequest);
    }
    return createUpdateCurrentAddress(patientAddressRequest);
  }

  public PatientAddressResponse addAddress(PatientAddressRequest patientAddressRequest) {

    findPatientById(patientAddressRequest.getPatientId());

    return createAndUpdateAddress(patientAddressRequest);
  }

  private PatientAddress updatePrimaryAddressAndRemoveCurrentAddress(PatientAddress primarySavePatientAddress) {

    patientAddressRepository.markPrimaryAddressAsCurrentAddress(primarySavePatientAddress.getId());
    primarySavePatientAddress.setIsCurrent(true);

    patientAddressRepository
        .findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(
            primarySavePatientAddress.getPatientId())
        .ifPresent(currentSaveAddress ->
            patientAddressRepository.deletePatientAddressById(currentSaveAddress.getId()));

    return primarySavePatientAddress;
  }

  public void setCurrentAddressSameAsPrimary(UUID patientId) {

    findPatientById(patientId);

    patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientId)
        .map(this::updatePrimaryAddressAndRemoveCurrentAddress)
        .orElseThrow(() -> new BusinessException(
            HttpStatus.NOT_FOUND, ErrorCode.RECORD_NOT_FOUND.getCode(), "Primary address not found"));
  }
}
