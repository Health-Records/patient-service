package com.health.record.patient_service.services;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.dto.PatientEmergencyContactRequest;
import com.health.record.patient_service.dto.PatientEmergencyContactResponse;
import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.entities.Patient;
import com.health.record.patient_service.entities.PatientAddress;
import com.health.record.patient_service.entities.PatientEmergencyContact;
import com.health.record.patient_service.enums.ErrorCode;
import com.health.record.patient_service.exceptions.BusinessException;
import com.health.record.patient_service.mappers.PatientAddressMapper;
import com.health.record.patient_service.mappers.PatientEmergencyContactMapper;
import com.health.record.patient_service.mappers.PatientMapper;
import com.health.record.patient_service.repository.PatientAddressRepository;
import com.health.record.patient_service.repository.PatientEmergencyContactRepository;
import com.health.record.patient_service.repository.PatientRepository;
import com.health.record.patient_service.utils.PatientNumberGenerator;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class PatientService {

  private final PatientRepository patientRepository;
  private final PatientAddressRepository patientAddressRepository;
  private final PatientEmergencyContactRepository patientEmergencyContactRepository;
  private final PatientAddressMapper patientAddressMapper;
  private final PatientEmergencyContactMapper patientEmergencyContactMapper;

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

    return patientRepository.findByIdAndIsDeletedFalse(patientId).orElseThrow(() -> {
      log.error("Patient not found with patientId: {}", patientId);
      return ErrorCode.PATIENT_NOT_FOUND.asBusinessException(HttpStatus.NOT_FOUND);
    });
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

    Optional<PatientAddress> existingPrimaryAddress =
        patientAddressRepository.findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(
            patientAddressRequest.getPatientId());

    // Primary also becomes current: remove the separate current row first so the
    // unique current-address index is free before the primary is marked current.
    if (Boolean.TRUE.equals(patientAddressRequest.getIsCurrent())) {
      patientAddressRepository
          .findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(
              patientAddressRequest.getPatientId())
          .ifPresent(this::softDeleteAddress);
    }

    PatientAddress patientAddress = existingPrimaryAddress
        .map(existingPatientAddress -> {
          patientAddressMapper.updatePatientAddressFromRequest(patientAddressRequest, existingPatientAddress);
          return existingPatientAddress;
        })
        .orElseGet(() ->
            patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest));

    PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);
    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
  }

  private boolean matchesPrimaryAddress(PatientAddress primaryAddress, PatientAddressRequest patientAddressRequest) {
    return Objects.equals(primaryAddress.getPatientId(), patientAddressRequest.getPatientId())
        && Objects.equals(primaryAddress.getAddressLine1(), patientAddressRequest.getAddressLine1())
        && Objects.equals(primaryAddress.getAddressLine2(), patientAddressRequest.getAddressLine2())
        && Objects.equals(primaryAddress.getCity(), patientAddressRequest.getCity())
        && Objects.equals(primaryAddress.getState(), patientAddressRequest.getState())
        && Objects.equals(primaryAddress.getPostalCode(), patientAddressRequest.getPostalCode())
        && Objects.equals(primaryAddress.getCountry(), patientAddressRequest.getCountry());
  }

  private PatientAddressResponse createUpdateCurrentAddress(PatientAddressRequest patientAddressRequest) {

    Optional<PatientAddress> existingCurrentAddress =
        patientAddressRepository.findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(
            patientAddressRequest.getPatientId());

    if (existingCurrentAddress.isPresent()) {
      // Prevent storing a current address that is identical to the primary;
      // the client should use the same-as-primary endpoint instead.
      patientAddressRepository
          .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientAddressRequest.getPatientId())
          .filter(primaryAddress -> matchesPrimaryAddress(primaryAddress, patientAddressRequest))
          .ifPresent(primaryAddress -> {
            throw ErrorCode.PRIMARY_AND_CURRENT_ADDRESS_SAME.asBusinessException(HttpStatus.CONFLICT);
          });

      // A distinct current row exists: update it in place.
      PatientAddress patientAddress = existingCurrentAddress.get();
      patientAddressMapper.updatePatientAddressFromRequest(patientAddressRequest, patientAddress);
      PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);
      return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
    }

    // No separate current row yet. Reject if it would duplicate the primary.
    patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientAddressRequest.getPatientId())
        .filter(primaryAddress -> matchesPrimaryAddress(primaryAddress, patientAddressRequest))
        .ifPresent(primaryAddress -> {
          throw ErrorCode.PRIMARY_AND_CURRENT_ADDRESS_SAME.asBusinessException(HttpStatus.CONFLICT);
        });

    // Primary is currently also the current address, and a different current
    // address is being added: demote the primary first (flush) so the new
    // current row can be inserted without violating the unique index.
    patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientAddressRequest.getPatientId())
        .filter(primaryAddress -> Boolean.TRUE.equals(primaryAddress.getIsCurrent()))
        .ifPresent(primaryAddress -> {
          primaryAddress.setIsCurrent(false);
          patientAddressRepository.saveAndFlush(primaryAddress);
        });

    PatientAddress patientAddress =
        patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest);
    PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);
    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
  }

  private PatientAddressResponse createAndUpdateAddress(PatientAddressRequest patientAddressRequest) {

    // An address row must always be primary and/or current.
    if (!Boolean.TRUE.equals(patientAddressRequest.getIsPrimary())
        && !Boolean.TRUE.equals(patientAddressRequest.getIsCurrent())) {
      throw new BusinessException(
          HttpStatus.BAD_REQUEST,
          ErrorCode.INVALID_REQUEST.getCode(),
          "At least one of isPrimary or isCurrent must be true");
    }

    if (Boolean.TRUE.equals(patientAddressRequest.getIsPrimary())) {
      return createUpdatePrimaryAddress(patientAddressRequest);
    }
    return createUpdateCurrentAddress(patientAddressRequest);
  }

  @Transactional
  public PatientAddressResponse addAddress(PatientAddressRequest patientAddressRequest) {

    findPatientById(patientAddressRequest.getPatientId());

    return createAndUpdateAddress(patientAddressRequest);
  }

  private void softDeleteAddress(PatientAddress patientAddress) {
    patientAddress.setDeleted(true);
    patientAddress.setDeletedAt(LocalDateTime.now());
    patientAddressRepository.saveAndFlush(patientAddress);
  }

  private void makeCurrentAddressSameAsPrimary(PatientAddress primaryAddress) {

    // Remove any separate current row before marking the primary as current so
    // the unique current-address index is never violated.
    patientAddressRepository
        .findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(primaryAddress.getPatientId())
        .ifPresent(this::softDeleteAddress);

    if (!Boolean.TRUE.equals(primaryAddress.getIsCurrent())) {
      primaryAddress.setIsCurrent(true);
      patientAddressRepository.saveAndFlush(primaryAddress);
    }
  }

  @Transactional
  public void setCurrentAddressSameAsPrimary(UUID patientId) {
    findPatientById(patientId);

    PatientAddress primaryAddress = patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientId)
        .orElseThrow(() -> new BusinessException(
            HttpStatus.NOT_FOUND, ErrorCode.RECORD_NOT_FOUND.getCode(), "Primary address not found"));

    makeCurrentAddressSameAsPrimary(primaryAddress);
  }

  private boolean checkContactNumberExists(UUID patientId, String contactNumber) {

    return patientEmergencyContactRepository.existsByPatientIdAndContactNumberAndIsDeletedFalse(
        patientId, contactNumber);
  }

  public PatientEmergencyContactResponse addEmergencyContact(PatientEmergencyContactRequest emergencyContactRequest) {
    // Verify Patient exsits or not
    findPatientById(emergencyContactRequest.getPatientId());

    // Verify contact number already exists
    if (checkContactNumberExists(
        emergencyContactRequest.getPatientId(), emergencyContactRequest.getContactNumber())) {
      throw ErrorCode.EMERGENCY_CONTACT_EXISTS.asBusinessException(HttpStatus.CONFLICT);
    }

    PatientEmergencyContact emergencyContact =
        patientEmergencyContactMapper.mapPatientEmergencyContactRequestToEntity(emergencyContactRequest);

    PatientEmergencyContact saveEmergencyContact = patientEmergencyContactRepository.save(emergencyContact);

    return patientEmergencyContactMapper.mapPatientEmergencyContactEntityToResponse(saveEmergencyContact);
  }

  public PatientEmergencyContact findPatientEmergencyContactById(UUID id) {
    return patientEmergencyContactRepository
        .findByIdAndIsDeletedFalse(id)
        .orElseThrow(() -> ErrorCode.EMERGENCY_CONTACT_NOT_FOUND.asBusinessException(HttpStatus.NOT_FOUND));
  }

  public void deleteEmergencyContact(UUID id) {
    PatientEmergencyContact patientEmergencyContact = findPatientEmergencyContactById(id);
    patientEmergencyContact.setDeleted(true);
    patientEmergencyContact.setDeletedAt(LocalDateTime.now());
    patientEmergencyContactRepository.saveAndFlush(patientEmergencyContact);
  }
}
