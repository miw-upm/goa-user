package es.upm.api.infrastructure.clients.support;

import es.upm.api.configurations.FeignConfig;
import es.upm.miw.mail.Email;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = GoaSupportClient.GOA_SUPPORT, configuration = FeignConfig.class)
public interface GoaSupportClient {
    String GOA_SUPPORT = "goa-support";
    String EMAILS = "/emails";
    String HTML = "/html";
    String COMPANY_PROFILE = "/company-profile";

    @GetMapping(COMPANY_PROFILE)
    CompanyProfile readCompanyProfile();

    @PostMapping(EMAILS + HTML)
    void sendHtml(@RequestBody Email email);

    record CompanyProfile(String tradeName, String legalName, String streetAddress, String postalCode, String city,
                          String province, String countryCode, String phone, String contactEmail, String privacyEmail,
                          String website, String taxId, String privacyPolicyUrl) {
    }
}
