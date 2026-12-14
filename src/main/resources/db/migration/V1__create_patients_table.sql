-- =====================================================
-- PATIENTS TABLE
-- =====================================================

CREATE TABLE patients
(
    -- Primary key
    id UUID PRIMARY KEY,

    -- Keycloak identity
    keycloak_user_id VARCHAR(255) NOT NULL UNIQUE,

    -- Patient identification
    patient_number VARCHAR(30) NOT NULL UNIQUE,

    -- Personal information
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name VARCHAR(100) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender VARCHAR(20) NOT NULL,

    -- Contact information
    email VARCHAR(255) NOT NULL UNIQUE,
    contact_number VARCHAR(20) NOT NULL,

    -- Medical information
    blood_group VARCHAR(20),

    -- Terms and conditions
    terms_accepted BOOLEAN NOT NULL,

    -- BaseEntity fields
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(3),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(3) DEFAULT NULL,
    version BIGINT NOT NULL DEFAULT 0,

    -- Constraints
    CONSTRAINT chk_patients_gender
        CHECK (gender IN ('MALE', 'FEMALE', 'OTHER')),

    CONSTRAINT chk_patients_blood_group
        CHECK (
            blood_group IS NULL OR blood_group IN (
                'A_POSITIVE',
                'A_NEGATIVE',
                'B_POSITIVE',
                'B_NEGATIVE',
                'AB_POSITIVE',
                'AB_NEGATIVE',
                'O_POSITIVE',
                'O_NEGATIVE'
            )
        ),

    CONSTRAINT chk_patients_terms_accepted
        CHECK (terms_accepted = TRUE)
);


-- =====================================================
-- PATIENT ADDRESSES TABLE
-- =====================================================

CREATE TABLE patient_addresses
(
    -- Primary key
    id UUID PRIMARY KEY,

    -- Patient reference
    patient_id UUID NOT NULL,

    -- Address information
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    address_line1 VARCHAR(200) NOT NULL,
    address_line2 VARCHAR(200),
    city VARCHAR(100) NOT NULL,
    state VARCHAR(100),
    postal_code VARCHAR(20),
    country VARCHAR(100) NOT NULL,

    -- BaseEntity fields
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(3),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(3) DEFAULT NULL,
    version BIGINT NOT NULL DEFAULT 0,

    -- Foreign key
    CONSTRAINT fk_patient_address_patient
        FOREIGN KEY (patient_id)
        REFERENCES patients(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_patient_addresses_patient_id
    ON patient_addresses (patient_id);

CREATE UNIQUE INDEX uq_patient_addresses_primary
    ON patient_addresses (patient_id)
    WHERE is_primary = TRUE AND is_deleted = FALSE;

CREATE UNIQUE INDEX uq_patient_addresses_current
    ON patient_addresses (patient_id)
    WHERE is_current = TRUE AND is_deleted = FALSE;


-- =====================================================
-- PATIENT EMERGENCY CONTACTS TABLE
-- =====================================================

CREATE TABLE patient_emergency_contacts
(
    -- Primary key
    id UUID PRIMARY KEY,

    -- Patient reference
    patient_id UUID NOT NULL,

    -- Emergency contact information
    name VARCHAR(100) NOT NULL,
    relationship VARCHAR(20) NOT NULL,
    contact_number VARCHAR(20) NOT NULL,

    -- BaseEntity fields
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(3),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(3) DEFAULT NULL,
    version BIGINT NOT NULL DEFAULT 0,

    -- Constraints
    CONSTRAINT chk_patient_emergency_contacts_relationship
        CHECK (relationship IN ('SPOUSE', 'PARENT', 'SIBLING', 'CHILD', 'FRIEND', 'CAREGIVER', 'OTHER')),

    -- Foreign key
    CONSTRAINT fk_patient_emergency_contact_patient
        FOREIGN KEY (patient_id)
        REFERENCES patients(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_patient_emergency_contacts_patient_id
    ON patient_emergency_contacts (patient_id);

CREATE UNIQUE INDEX uq_patient_emergency_contacts_contact_number
    ON patient_emergency_contacts (patient_id, contact_number)
    WHERE is_deleted = FALSE;