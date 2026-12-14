package com.health.record.patient_service.mappers;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.entities.PatientAddress;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PatientAddressMapper {

  PatientAddress mapPatientAddressRequestToPatientAddressEntity(PatientAddressRequest addressRequest);

  PatientAddressResponse mapPatientAddressEntityToPatientAddressResponse(PatientAddress patientAddress);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "updatedAt", ignore = true)
  @Mapping(target = "deleted", ignore = true)
  @Mapping(target = "deletedAt", ignore = true)
  @Mapping(target = "version", ignore = true)
  void updatePatientAddressFromRequest(
      PatientAddressRequest patientAddressRequest, @MappingTarget PatientAddress patientAddress);
}
