package com.ecms.security;

import com.ecms.entity.Patient;
import com.ecms.repository.CareSessionRepository;
import com.ecms.repository.ChatSessionRepository;
import com.ecms.repository.EyeglassOrderRepository;
import com.ecms.repository.EyeglassPrescriptionRepository;
import com.ecms.repository.InvoiceRepository;
import com.ecms.repository.PatientRepository;
import com.ecms.repository.PatientServiceSubscriptionRepository;
import com.ecms.repository.PrescriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Chặn IDOR: bệnh nhân chỉ truy cập được dữ liệu của chính mình.
 * Dùng trong @PreAuthorize("@ownership.xxx(#id, authentication)").
 *
 * Nhân viên luôn được cho qua ở đây vì SecurityConfig đã giới hạn role theo URL.
 * Bản ghi không tồn tại cũng trả false với bệnh nhân, để không dò được ID nào có thật.
 */
@Component("ownership")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OwnershipGuard {

    private final PatientRepository patientRepository;
    private final InvoiceRepository invoiceRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final EyeglassPrescriptionRepository eyeglassPrescriptionRepository;
    private final EyeglassOrderRepository eyeglassOrderRepository;
    private final PatientServiceSubscriptionRepository subscriptionRepository;
    private final CareSessionRepository careSessionRepository;
    private final ChatSessionRepository chatSessionRepository;

    public boolean patient(Long patientId, Authentication auth) {
        return !isPatient(auth) || (patientId != null && patientId.equals(currentPatientId(auth)));
    }

    public boolean invoice(Long id, Authentication auth) {
        return !isPatient(auth) || owns(invoiceRepository.findById(id).map(i -> i.getPatient()), auth);
    }

    public boolean prescription(Long id, Authentication auth) {
        return !isPatient(auth) || owns(prescriptionRepository.findById(id).map(p -> p.getPatient()), auth);
    }

    /** Chỉ bác sĩ đã kê đơn mới được xóa đơn. */
    public boolean prescribedBy(Long id, Authentication auth) {
        return prescriptionRepository.findById(id)
                .map(p -> p.getDoctor().getUser())
                .map(user -> user.getEmail().equalsIgnoreCase(auth.getName()))
                .orElse(false);
    }

    public boolean eyeglassPrescription(Long id, Authentication auth) {
        return !isPatient(auth) || owns(eyeglassPrescriptionRepository.findById(id).map(p -> p.getPatient()), auth);
    }

    public boolean eyeglassOrder(Long id, Authentication auth) {
        return !isPatient(auth) || owns(eyeglassOrderRepository.findById(id).map(o -> o.getPatient()), auth);
    }

    public boolean subscription(Long id, Authentication auth) {
        return !isPatient(auth) || owns(subscriptionRepository.findById(id).map(s -> s.getPatient()), auth);
    }

    public boolean careSession(Long id, Authentication auth) {
        return !isPatient(auth) || owns(careSessionRepository.findById(id).map(s -> s.getPatient()), auth);
    }

    public boolean chatSession(Long id, Authentication auth) {
        return !isPatient(auth) || owns(chatSessionRepository.findById(id).map(s -> s.getPatient()), auth);
    }

    private boolean owns(Optional<Patient> owner, Authentication auth) {
        return owner.map(p -> p.getId().equals(currentPatientId(auth))).orElse(false);
    }

    private Long currentPatientId(Authentication auth) {
        return patientRepository.findByUser_Email(auth.getName()).map(p -> p.getId()).orElse(null);
    }

    private boolean isPatient(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_PATIENT".equals(a.getAuthority()));
    }
}
