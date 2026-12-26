package com.ecms.security;

import com.ecms.config.CorsConfig;
import com.ecms.config.SecurityConfig;
import com.ecms.entity.Invoice;
import com.ecms.entity.Patient;
import com.ecms.repository.InvoiceRepository;
import com.ecms.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Kiểm tra phân quyền của mọi endpoint mà KHÔNG cần database: controller và SecurityConfig là thật,
 * service và repository là mock.
 */
@WebMvcTest(properties = "logging.level.com.ecms.exception=off") // lỗi do mock là bình thường
class SecurityRulesTest {

    private static final long MINE = 1L;
    private static final long OTHERS = 2L;
    private static final String EMAIL = "patient@ecms.test";
    private static final List<String> ROLES = List.of("PATIENT", "DOCTOR", "RECEPTIONIST", "NURSE",
            "LAB_TECHNICIAN", "PHARMACIST", "MANAGER", "ADMIN");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PatientRepository patients;
    @Autowired
    private InvoiceRepository invoices;
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @ParameterizedTest
    @CsvSource({
            "GET,    /api/v1/invoices",
            "POST,   /api/v1/invoices",
            "PATCH,  /api/v1/invoices/1/issue",
            "GET,    /api/v1/eyeglass-orders",
            "PUT,    /api/v1/eyeglass-orders/1/pickup",
            "PATCH,  /api/v1/eyeglass-orders/1/confirm",
            "PATCH,  /api/v1/eyeglass-orders/1/cancel",
            "DELETE, /api/v1/prescriptions/1",
            "GET,    /api/v1/chat/sessions",
            "GET,    /api/v1/staffs",
            "GET,    /api/v1/subscriptions",
            "GET,    /api/v1/subscriptions/patient/2",
            "GET,    /api/v1/care-sessions",
            "GET,    /api/v1/emr/patient/1/history",
            "GET,    /api/v1/duong-dan-chua-khai-bao"
    })
    void patientIsBlockedFromStaffEndpoints(String method, String url) throws Exception {
        assertEquals(403, statusAs("PATIENT", method, url));
    }

    @ParameterizedTest
    @CsvSource({
            "GET,   /api/v1/prescriptions/patient/%d",
            "GET,   /api/v1/eyeglass-prescriptions/patient/%d",
            "GET,   /api/v1/eyeglass-orders/patient/%d",
            "GET,   /api/v1/invoices/%d",
            "PATCH, /api/v1/invoices/%d/cancel",
            "GET,   /api/v1/payments/invoice/%d/status"
    })
    void patientOnlyReachesOwnRecords(String method, String url) throws Exception {
        givenPatientOwnsInvoice();
        assertNotEquals(403, statusAs("PATIENT", method, url.formatted(MINE)));
        assertEquals(403, statusAs("PATIENT", method, url.formatted(OTHERS)));
    }

    @ParameterizedTest
    @CsvSource({
            "RECEPTIONIST,   GET,   /api/v1/invoices",
            "RECEPTIONIST,   GET,   /api/v1/invoices/2",
            "RECEPTIONIST,   PATCH, /api/v1/eyeglass-orders/1/confirm",
            "RECEPTIONIST,   GET,   /api/v1/rooms/by-service/1",
            "RECEPTIONIST,   GET,   /api/v1/chat/sessions/2/messages",
            "LAB_TECHNICIAN, PUT,   /api/v1/eyeglass-orders/1/pickup",
            "PHARMACIST,     GET,   /api/v1/prescriptions/2/pdf",
            "DOCTOR,         GET,   /api/v1/prescriptions/patient/2",
            "DOCTOR,         GET,   /api/v1/lab/technicians",
            "MANAGER,        GET,   /api/v1/staffs"
    })
    void staffKeepTheirAccess(String role, String method, String url) throws Exception {
        assertNotEquals(403, statusAs(role, method, url));
    }

    @Test
    void anonymousGets401() throws Exception {
        assertEquals(401, mvc.perform(get("/api/v1/invoices")).andReturn().getResponse().getStatus());
    }

    // SecurityConfig kết thúc bằng denyAll: endpoint mới mà quên khai báo quyền sẽ làm test này đỏ.
    @Test
    void everyEndpointIsReachableBySomeRole() throws Exception {
        givenPatientOwnsInvoice();
        List<String> unreachable = new ArrayList<>();
        for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith("/api/")) {
                    continue;
                }
                String url = pattern.replaceAll("\\{[^/]+}", "1");
                for (var method : info.getMethodsCondition().getMethods()) {
                    boolean reachable = false;
                    for (String role : ROLES) {
                        reachable = reachable || statusAs(role, method.name(), url) != 403;
                    }
                    if (!reachable) {
                        unreachable.add(method + " " + pattern);
                    }
                }
            }
        }
        // Đường này cần đơn thuốc thật trong DB để xác định bác sĩ kê đơn.
        unreachable.remove("DELETE /api/v1/prescriptions/{id}");
        assertTrue(unreachable.isEmpty(), () -> "Chưa khai báo quyền trong SecurityConfig: " + unreachable);
    }

    private void givenPatientOwnsInvoice() {
        Patient me = Patient.builder().id(MINE).build();
        Patient other = Patient.builder().id(OTHERS).build();
        Mockito.when(patients.findByUser_Email(EMAIL)).thenReturn(Optional.of(me));
        Mockito.when(invoices.findById(MINE)).thenReturn(Optional.of(Invoice.builder().patient(me).build()));
        Mockito.when(invoices.findById(OTHERS)).thenReturn(Optional.of(Invoice.builder().patient(other).build()));
    }

    private int statusAs(String role, String method, String url) throws Exception {
        try {
            return mvc.perform(request(HttpMethod.valueOf(method), url)
                            .with(user(EMAIL).roles(role))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andReturn().getResponse().getStatus();
        } catch (jakarta.servlet.ServletException e) {
            return 500; // đã qua lớp phân quyền, lỗi do service là mock
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @ComponentScan({"com.ecms.controller", "com.ecms.exception"})
    @Import({SecurityConfig.class, CorsConfig.class, JwtAuthFilter.class, OwnershipGuard.class})
    static class TestApp {

        // Tạo mock cho mọi dependency (service, repository...) mà controller và lớp bảo mật cần.
        @Bean
        static BeanFactoryPostProcessor mockDependencies() {
            return factory -> {
                var scanner = new ClassPathScanningCandidateComponentProvider(false);
                scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
                List<Class<?>> consumers = new ArrayList<>(List.of(JwtAuthFilter.class, OwnershipGuard.class));
                for (BeanDefinition controller : scanner.findCandidateComponents("com.ecms.controller")) {
                    consumers.add(org.springframework.util.ClassUtils
                            .resolveClassName(controller.getBeanClassName(), null));
                }
                for (Class<?> consumer : consumers) {
                    for (Class<?> dependency : consumer.getDeclaredConstructors()[0].getParameterTypes()) {
                        if (dependency.getName().startsWith("com.ecms.")
                                && factory.getBeanNamesForType(dependency, true, false).length == 0) {
                            factory.registerSingleton(dependency.getName(), Mockito.mock(dependency));
                        }
                    }
                }
            };
        }

        @Bean
        org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate() {
            return Mockito.mock(org.springframework.messaging.simp.SimpMessagingTemplate.class);
        }
    }
}
