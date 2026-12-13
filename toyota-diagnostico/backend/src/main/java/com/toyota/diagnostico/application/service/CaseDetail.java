package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.Attachment;
import com.toyota.diagnostico.domain.model.CaseStateHistory;
import com.toyota.diagnostico.domain.model.TechnicalCase;

import java.util.List;

public record CaseDetail(TechnicalCase technicalCase, List<Attachment> attachments, List<CaseStateHistory> history) {
}
