package com.toyota.diagnostico.application.service;

import java.util.UUID;

public record CreateCaseCommand(UUID plantId, UUID lineId, UUID assetId, String equipmentFamily,
                                String symptoms, String operationalContext) {
}
