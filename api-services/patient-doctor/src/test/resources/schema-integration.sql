CREATE TABLE IF NOT EXISTS patient_doctor (
    id UUID PRIMARY KEY,
    patient_id VARCHAR(36) NOT NULL,
    doctor_id VARCHAR(36) NOT NULL,
    study_id VARCHAR(36) NOT NULL,
    study_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_patient_doctor_natural UNIQUE (patient_id, doctor_id, study_id)
);
