package com.health.record.patient_service.mappers;

import com.health.record.patient_service.dto.PatientRegistrationRequest;
import com.health.record.patient_service.dto.PatientResponse;
import com.health.record.patient_service.entities.Patient;
import com.health.record.patient_service.entities.PatientAddress;
import com.health.record.patient_service.entities.PatientEmergencyContact;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PatientMapper {

  Patient mapPatientRegistrationRequestToPatientEntity(PatientRegistrationRequest patientRegistrationRequest);

  @Mapping(source = "patient.phone", target = "phone")
  @Mapping(source = "patient.id", target = "id")
  @Mapping(source = "patient.createdAt", target = "createdAt")
  @Mapping(source = "patient.updatedAt", target = "updatedAt")
  PatientResponse mapPatientEntityToPatientResponse(
      Patient patient, List<PatientAddress> addresses, List<PatientEmergencyContact> emergencyContacts);
}
