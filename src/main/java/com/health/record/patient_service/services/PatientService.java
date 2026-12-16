package com.health.record.patient_service.services;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.dto.PatientEmergencyContactRequest;
import com.health.record.patient_service.dto.PatientEmergencyContactResponse;
import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.dto.PatientUpdateRequest;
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
import org.springframework.dao.DataIntegrityViolationException;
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

  private void validateRegistration(PatientRegistrationRequest request) {

    if (patientRepository.findByEmail(request.getEmail()).isPresent()) {
      throw ErrorCode.PATIENT_ALREADY_EXISTS.asBusinessException(HttpStatus.CONFLICT);
    }

    if (!request.getTermsAccepted()) {
      throw ErrorCode.ACCEPT_TERM.asBusinessException(HttpStatus.CONFLICT);
    }
  }

  private String createKeycloakUser(PatientRegistrationRequest request) {

    return keycloakAdminService.createUser(
        request.getEmail(), request.getFirstName(), request.getLastName(), request.getPassword());
  }

  private void assignPatientRole(String keycloakUserId) {

    keycloakAdminService.assignPatientRole(keycloakUserId);
  }

  private Patient persistPatient(PatientRegistrationRequest request, String keycloakUserId) {

    try {
      return transactionTemplate.execute(status -> {
        Patient patient = patientMapper.mapPatientRegistrationRequestToPatientEntity(request);

        patient.setKeycloakUserId(keycloakUserId);
        patient.setPatientNumber(generateUniquePatientNumber());

        return patientRepository.save(patient);
      });
    } catch (DataIntegrityViolationException ex) {
      throw ErrorCode.PATIENT_ALREADY_EXISTS.asBusinessException(HttpStatus.CONFLICT);
    }
  }

  private String generateUniquePatientNumber() {

    String patientNumber;

    do {
      patientNumber = patientNumberGenerator.generate();
    } while (patientRepository.findByPatientNumber(patientNumber).isPresent());

    return patientNumber;
  }

  private void compensateKeycloakUser(String keycloakUserId, RuntimeException originalException) {

    try {
      keycloakAdminService.deleteUser(keycloakUserId);

    } catch (RuntimeException compensationException) {

      originalException.addSuppressed(compensationException);
    }
  }

  private Patient findCurrentPatient(String keycloakUserId) {

    return patientRepository
        .findByKeycloakUserIdAndIsDeletedFalse(keycloakUserId)
        .orElseThrow(() -> {
          log.error("Patient not found for keycloakUserId: {}", keycloakUserId);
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
  public PatientResponse getMyPatientProfile(String keycloakUserId) {

    Patient patient = findCurrentPatient(keycloakUserId);
    List<PatientAddress> patientAddresses = findPatientAddressByPatientId(patient.getId());
    List<PatientEmergencyContact> patientEmergencyContacts = findEmergencyContactsByPatientId(patient.getId());

    return patientMapper.mapPatientEntityToPatientResponse(patient, patientAddresses, patientEmergencyContacts);
  }

  @Transactional
  public PatientResponse updateMyPatientProfile(String keycloakUserId, PatientUpdateRequest patientUpdateRequest) {

    Patient patient = findCurrentPatient(keycloakUserId);
    patientMapper.updatePatientFromRequest(patientUpdateRequest, patient);
    Patient savedPatient = patientRepository.save(patient);

    List<PatientAddress> patientAddresses = findPatientAddressByPatientId(savedPatient.getId());
    List<PatientEmergencyContact> patientEmergencyContacts = findEmergencyContactsByPatientId(savedPatient.getId());
    return patientMapper.mapPatientEntityToPatientResponse(
        savedPatient, patientAddresses, patientEmergencyContacts);
  }

  private PatientAddressResponse createUpdatePrimaryAddress(
      UUID patientId, PatientAddressRequest patientAddressRequest) {

    Optional<PatientAddress> existingPrimaryAddress =
        patientAddressRepository.findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientId);

    if (Boolean.TRUE.equals(patientAddressRequest.getIsCurrent())) {
      patientAddressRepository
          .findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(patientId)
          .ifPresent(this::softDeleteAddress);
    }

    PatientAddress patientAddress = existingPrimaryAddress
        .map(existingPatientAddress -> {
          patientAddressMapper.updatePatientAddressFromRequest(patientAddressRequest, existingPatientAddress);
          existingPatientAddress.setPatientId(patientId);
          return existingPatientAddress;
        })
        .orElseGet(() -> {
          PatientAddress newAddress =
              patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest);
          newAddress.setPatientId(patientId);
          return newAddress;
        });

    PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);
    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
  }

  private boolean matchesPrimaryAddress(PatientAddress primaryAddress, PatientAddressRequest patientAddressRequest) {
    return Objects.equals(primaryAddress.getAddressLine1(), patientAddressRequest.getAddressLine1())
        && Objects.equals(primaryAddress.getAddressLine2(), patientAddressRequest.getAddressLine2())
        && Objects.equals(primaryAddress.getCity(), patientAddressRequest.getCity())
        && Objects.equals(primaryAddress.getState(), patientAddressRequest.getState())
        && Objects.equals(primaryAddress.getPostalCode(), patientAddressRequest.getPostalCode())
        && Objects.equals(primaryAddress.getCountry(), patientAddressRequest.getCountry());
  }

  private PatientAddressResponse createUpdateCurrentAddress(
      UUID patientId, PatientAddressRequest patientAddressRequest) {

    Optional<PatientAddress> existingCurrentAddress =
        patientAddressRepository.findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(patientId);

    if (existingCurrentAddress.isPresent()) {
      patientAddressRepository
          .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientId)
          .filter(primaryAddress -> matchesPrimaryAddress(primaryAddress, patientAddressRequest))
          .ifPresent(primaryAddress -> {
            throw ErrorCode.PRIMARY_AND_CURRENT_ADDRESS_SAME.asBusinessException(HttpStatus.CONFLICT);
          });

      PatientAddress patientAddress = existingCurrentAddress.get();
      patientAddressMapper.updatePatientAddressFromRequest(patientAddressRequest, patientAddress);
      patientAddress.setPatientId(patientId);
      PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);
      return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
    }

    patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientId)
        .filter(primaryAddress -> matchesPrimaryAddress(primaryAddress, patientAddressRequest))
        .ifPresent(primaryAddress -> {
          throw ErrorCode.PRIMARY_AND_CURRENT_ADDRESS_SAME.asBusinessException(HttpStatus.CONFLICT);
        });

    patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patientId)
        .filter(primaryAddress -> Boolean.TRUE.equals(primaryAddress.getIsCurrent()))
        .ifPresent(primaryAddress -> {
          primaryAddress.setIsCurrent(false);
          patientAddressRepository.saveAndFlush(primaryAddress);
        });

    PatientAddress patientAddress =
        patientAddressMapper.mapPatientAddressRequestToPatientAddressEntity(patientAddressRequest);
    patientAddress.setPatientId(patientId);
    PatientAddress savedPatientAddress = patientAddressRepository.save(patientAddress);
    return patientAddressMapper.mapPatientAddressEntityToPatientAddressResponse(savedPatientAddress);
  }

  private PatientAddressResponse createAndUpdateAddress(UUID patientId, PatientAddressRequest patientAddressRequest) {

    if (!Boolean.TRUE.equals(patientAddressRequest.getIsPrimary())
        && !Boolean.TRUE.equals(patientAddressRequest.getIsCurrent())) {
      throw new BusinessException(
          HttpStatus.BAD_REQUEST,
          ErrorCode.INVALID_REQUEST.getCode(),
          "At least one of isPrimary or isCurrent must be true");
    }

    if (Boolean.TRUE.equals(patientAddressRequest.getIsPrimary())) {
      return createUpdatePrimaryAddress(patientId, patientAddressRequest);
    }
    return createUpdateCurrentAddress(patientId, patientAddressRequest);
  }

  @Transactional
  public PatientAddressResponse addMyAddress(String keycloakUserId, PatientAddressRequest patientAddressRequest) {

    Patient patient = findCurrentPatient(keycloakUserId);

    return createAndUpdateAddress(patient.getId(), patientAddressRequest);
  }

  private void softDeleteAddress(PatientAddress address) {
    address.setDeleted(true);
    address.setDeletedAt(LocalDateTime.now());
    patientAddressRepository.saveAndFlush(address);
  }

  @Transactional
  public void setMyCurrentAddressSameAsPrimary(String keycloakUserId) {

    Patient patient = findCurrentPatient(keycloakUserId);

    PatientAddress primaryAddress = patientAddressRepository
        .findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(patient.getId())
        .orElseThrow(() -> {
          log.error("Primary address not found for patientId: {}", patient.getId());
          return new BusinessException(
              HttpStatus.NOT_FOUND, ErrorCode.RECORD_NOT_FOUND.getCode(), "Primary address not found");
        });

    if (Boolean.TRUE.equals(primaryAddress.getIsCurrent())) {
      return;
    }

    patientAddressRepository
        .findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(patient.getId())
        .ifPresent(this::softDeleteAddress);

    primaryAddress.setIsCurrent(true);
    patientAddressRepository.save(primaryAddress);
  }

  private boolean checkContactNumberExists(UUID patientId, String contactNumber) {

    return patientEmergencyContactRepository.existsByPatientIdAndContactNumberAndIsDeletedFalse(
        patientId, contactNumber);
  }

  public PatientEmergencyContactResponse addMyEmergencyContact(
      String keycloakUserId, PatientEmergencyContactRequest emergencyContactRequest) {

    Patient patient = findCurrentPatient(keycloakUserId);

    if (checkContactNumberExists(patient.getId(), emergencyContactRequest.getContactNumber())) {
      throw ErrorCode.EMERGENCY_CONTACT_EXISTS.asBusinessException(HttpStatus.CONFLICT);
    }

    PatientEmergencyContact emergencyContact =
        patientEmergencyContactMapper.mapPatientEmergencyContactRequestToEntity(emergencyContactRequest);
    emergencyContact.setPatientId(patient.getId());

    PatientEmergencyContact saveEmergencyContact = patientEmergencyContactRepository.save(emergencyContact);

    return patientEmergencyContactMapper.mapPatientEmergencyContactEntityToResponse(saveEmergencyContact);
  }

  public PatientEmergencyContact findPatientEmergencyContactById(UUID id) {
    return patientEmergencyContactRepository
        .findByIdAndIsDeletedFalse(id)
        .orElseThrow(() -> ErrorCode.EMERGENCY_CONTACT_NOT_FOUND.asBusinessException(HttpStatus.NOT_FOUND));
  }

  @Transactional
  public void deleteMyEmergencyContact(String keycloakUserId, UUID contactId) {
    Patient patient = findCurrentPatient(keycloakUserId);
    PatientEmergencyContact patientEmergencyContact = findPatientEmergencyContactById(contactId);
    if (!patient.getId().equals(patientEmergencyContact.getPatientId())) {
      throw ErrorCode.ACCESS_DENIED.asBusinessException(HttpStatus.FORBIDDEN);
    }
    patientEmergencyContact.setDeleted(true);
    patientEmergencyContact.setDeletedAt(LocalDateTime.now());
    patientEmergencyContactRepository.saveAndFlush(patientEmergencyContact);
  }
}
