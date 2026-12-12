package com.health.record.patient_service.mappers;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.entities.PatientAddress;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PatientAddressMapper {

  PatientAddress mapPatientAddressRequestToPatientAddressEntity(PatientAddressRequest addressRequest);

  PatientAddressResponse mapPatientAddressEntityToPatientAddressResponse(PatientAddress patientAddress);

  @Mapping(source = "savePatientAddress.id", target = "id")
  @Mapping(source = "patientAddressRequest.patientId", target = "patientId")
  @Mapping(source = "patientAddressRequest.isPrimary", target = "isPrimary")
  @Mapping(source = "patientAddressRequest.isCurrent", target = "isCurrent")
  @Mapping(source = "patientAddressRequest.addressLine1", target = "addressLine1")
  @Mapping(source = "patientAddressRequest.addressLine2", target = "addressLine2")
  @Mapping(source = "patientAddressRequest.city", target = "city")
  @Mapping(source = "patientAddressRequest.country", target = "country")
  @Mapping(source = "patientAddressRequest.state", target = "state")
  @Mapping(source = "patientAddressRequest.postalCode", target = "postalCode")
  PatientAddress mapExsitingPatientAddressWithPatientAddressRequest(
      PatientAddress savePatientAddress, PatientAddressRequest patientAddressRequest);
}
