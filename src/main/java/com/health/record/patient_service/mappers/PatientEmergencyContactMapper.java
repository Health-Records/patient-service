package com.health.record.patient_service.mappers;

import com.health.record.patient_service.dto.PatientEmergencyContactRequest;
import com.health.record.patient_service.dto.PatientEmergencyContactResponse;
import com.health.record.patient_service.entities.PatientEmergencyContact;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PatientEmergencyContactMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "updatedAt", ignore = true)
  @Mapping(target = "deleted", ignore = true)
  @Mapping(target = "deletedAt", ignore = true)
  @Mapping(target = "version", ignore = true)
  PatientEmergencyContact mapPatientEmergencyContactRequestToEntity(
      PatientEmergencyContactRequest patientEmergencyContactRequest);

  PatientEmergencyContactResponse mapPatientEmergencyContactEntityToResponse(
      PatientEmergencyContact patientEmergencyContact);
}
