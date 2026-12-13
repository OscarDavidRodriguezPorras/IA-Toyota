package com.toyota.diagnostico.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technical_cases")
public class TechnicalCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "public_code", nullable = false, unique = true, length = 20, updatable = false)
    private String publicCode;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private UUID reporterId;

    @Column(name = "plant_id", nullable = false, updatable = false)
    private UUID plantId;

    @Column(name = "line_id", nullable = false, updatable = false)
    private UUID lineId;

    @Column(name = "asset_id", nullable = false, updatable = false)
    private UUID assetId;

    @Column(name = "equipment_family", nullable = false, length = 120)
    private String equipmentFamily;

    @Column(nullable = false)
    private String symptoms;

    @Column(name = "operational_context")
    private String operationalContext;

    @Column(length = 80)
    private String category;

    @Column(length = 80)
    private String subcategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 20)
    private RiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CaseStatus status = CaseStatus.RECIBIDO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TechnicalCase() {
    }

    public TechnicalCase(String publicCode, UUID reporterId, UUID plantId, UUID lineId, UUID assetId,
                         String equipmentFamily, String symptoms, String operationalContext) {
        this.publicCode = publicCode;
        this.reporterId = reporterId;
        this.plantId = plantId;
        this.lineId = lineId;
        this.assetId = assetId;
        this.equipmentFamily = equipmentFamily;
        this.symptoms = symptoms;
        this.operationalContext = operationalContext;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getPublicCode() {
        return publicCode;
    }

    public UUID getReporterId() {
        return reporterId;
    }

    public UUID getPlantId() {
        return plantId;
    }

    public UUID getLineId() {
        return lineId;
    }

    public UUID getAssetId() {
        return assetId;
    }

    public String getEquipmentFamily() {
        return equipmentFamily;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public String getOperationalContext() {
        return operationalContext;
    }

    public String getCategory() {
        return category;
    }

    public String getSubcategory() {
        return subcategory;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public CaseStatus getStatus() {
        return status;
    }

    /** Solo debe invocarse desde el servicio de transiciones, que valida la máquina de estados. */
    public void setStatus(CaseStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
