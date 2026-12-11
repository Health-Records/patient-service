package com.health.record.patient_service.mappers;

import com.health.record.patient_service.dto.PatientAddressRequest;
import com.health.record.patient_service.dto.PatientAddressResponse;
import com.health.record.patient_service.entities.PatientAddress;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PatientAddressMapper {

  PatientAddress mapPatientAddressRequestToPatientAddressEntity(PatientAddressRequest addressRequest);

  PatientAddressResponse mapPatientAddressEntityToPatientAddressResponse(PatientAddress patientAddress);
}
