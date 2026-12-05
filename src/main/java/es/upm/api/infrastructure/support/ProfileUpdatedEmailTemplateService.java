package es.upm.api.infrastructure.support;

import es.upm.api.infrastructure.clients.support.GoaSupportClient.CompanyProfile;
import es.upm.miw.device.DeviceInfo;
import es.upm.miw.exception.InfrastructureException;
import es.upm.miw.mail.Email;
import es.upm.miw.mail.EmailTemplateRenderer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProfileUpdatedEmailTemplateService {
    private static final String PROFILE_UPDATED_SUBJECT = "Actualización de perfil en %s";
    private static final String HTML_TEMPLATE_PATH = "templates/email/profile-updated.html";
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final CompanyProfileService companyProfileService;

    public Email buildHtmlEmail(String to, String firstName, String mobile, DeviceInfo deviceInfo) {
        CompanyProfile company = this.companyProfileService.read();
        if (company == null) {
            throw new InfrastructureException("El perfil de empresa no está disponible");
        }
        String body = EmailTemplateRenderer.render(HTML_TEMPLATE_PATH, Map.ofEntries(
                Map.entry("FIRST_NAME", firstName),
                Map.entry("UPDATED_AT", LocalDateTime.now().format(DATE_TIME_FORMATTER)),
                Map.entry("MOBILE", "******" + mobile.substring(mobile.length() - 3)),
                Map.entry("DEVICE_TYPE", deviceInfo.getDeviceType()),
                Map.entry("OPERATING_SYSTEM", deviceInfo.getOperatingSystem()),
                Map.entry("BROWSER", deviceInfo.getBrowser()),
                Map.entry("COMPANY_NAME", HtmlUtils.htmlEscape(company.tradeName())),
                Map.entry("COMPANY_LEGAL_NAME", HtmlUtils.htmlEscape(company.legalName())),
                Map.entry("COMPANY_ADDRESS", HtmlUtils.htmlEscape(company.streetAddress())),
                Map.entry("COMPANY_PHONE", HtmlUtils.htmlEscape(company.phone())),
                Map.entry("PRIVACY_EMAIL", HtmlUtils.htmlEscape(company.privacyEmail())),
                Map.entry("PRIVACY_POLICY_URL", HtmlUtils.htmlEscape(company.privacyPolicyUrl()))
        ));
        return Email.builder()
                .to(to)
                .subject(PROFILE_UPDATED_SUBJECT.formatted(company.tradeName()))
                .body(body)
                .build();
    }
}
