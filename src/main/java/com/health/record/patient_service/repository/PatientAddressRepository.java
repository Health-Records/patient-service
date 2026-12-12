package com.health.record.patient_service.repository;

import com.health.record.patient_service.entities.PatientAddress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PatientAddressRepository extends JpaRepository<PatientAddress, UUID> {

  List<PatientAddress> findByPatientIdAndIsDeletedFalse(UUID patientId);

  Optional<PatientAddress> findByPatientIdAndIsPrimaryTrueAndIsDeletedFalse(UUID patientId);

  Optional<PatientAddress> findByPatientIdAndIsPrimaryFalseAndIsCurrentTrueAndIsDeletedFalse(UUID patientId);

  @Modifying
  @Query(
      value =
          "update patient_addresses set is_deleted = true, updated_at = NOW(), version = version+1, deleted_at = NOW() where id =:id",
      nativeQuery = true)
  int deletePatientAddressById(UUID id);

  @Modifying
  @Query(
      value =
          "update patient_addresses set is_current = true, updated_at = NOW(), version = version+1 where id =:id",
      nativeQuery = true)
  int markPrimaryAddressAsCurrentAddress(UUID id);
}
