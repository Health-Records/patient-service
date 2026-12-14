package com.health.record.patient_service.repository;

import com.health.record.patient_service.entities.PatientEmergencyContact;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientEmergencyContactRepository extends JpaRepository<PatientEmergencyContact, UUID> {

  List<PatientEmergencyContact> findByPatientIdAndIsDeletedFalse(UUID patientId);

  boolean existsByPatientIdAndContactNumberAndIsDeletedFalse(UUID patientId, String contactNumber);

  Optional<PatientEmergencyContact> findByIdAndIsDeletedFalse(UUID id);
}
