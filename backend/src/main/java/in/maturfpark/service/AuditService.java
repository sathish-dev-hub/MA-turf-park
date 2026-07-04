package in.maturfpark.service;

import in.maturfpark.domain.entity.AuditLog;
import in.maturfpark.domain.repository.AuditLogRepository;
import in.maturfpark.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String entityType, Long entityId, Map<String, Object> payload) {
        AuditLog log = AuditLog.builder()
                .adminUserId(SecurityUtil.currentAdminId())
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .payload(payload)
                .build();
        auditLogRepository.save(log);
    }
}
