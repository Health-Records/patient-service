package com.health.record.patient_service.mappers;

import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.dto.PatientUpdateRequest;
import com.health.record.patient_service.entities.Patient;
import com.health.record.patient_service.entities.PatientAddress;
import com.health.record.patient_service.entities.PatientEmergencyContact;
import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(
    componentModel = "spring",
    unmappedTargetPolicy = ReportingPolicy.IGNORE,
    uses = PatientEmergencyContactMapper.class)
public interface PatientMapper {

  Patient mapPatientRegistrationRequestToPatientEntity(PatientRegistrationRequest patientRegistrationRequest);

  @Mapping(source = "patient.contactNumber", target = "contactNumber")
  @Mapping(source = "patient.id", target = "id")
  @Mapping(source = "patient.createdAt", target = "createdAt")
  @Mapping(source = "patient.updatedAt", target = "updatedAt")
  PatientResponse mapPatientEntityToPatientResponse(
      Patient patient, List<PatientAddress> addresses, List<PatientEmergencyContact> emergencyContacts);

  @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
  @Mapping(target = "id", ignore = true)
  @Mapping(target = "keycloakUserId", ignore = true)
  @Mapping(target = "patientNumber", ignore = true)
  @Mapping(target = "email", ignore = true)
  @Mapping(target = "termsAccepted", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "updatedAt", ignore = true)
  @Mapping(target = "deleted", ignore = true)
  @Mapping(target = "deletedAt", ignore = true)
  @Mapping(target = "version", ignore = true)
  void updatePatientFromRequest(PatientUpdateRequest patientUpdateRequest, @MappingTarget Patient patient);
}
