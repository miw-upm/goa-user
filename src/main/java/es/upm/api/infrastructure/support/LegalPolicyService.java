package es.upm.api.infrastructure.support;

import es.upm.api.infrastructure.clients.email.GoaSupportClient.CompanyProfile;
import es.upm.miw.exception.InfrastructureException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class LegalPolicyService {
    private static final String LOCATION_PATTERN = "classpath:legal/lopd.*.html";
    private static final String SECTION_SEPARATOR = "<!-- consent-section -->";
    private static final Pattern FILE_PATTERN =
            Pattern.compile("lopd\\.(\\d{4}-\\d{2}-\\d{2})\\.html");
    private final ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    private final CompanyProfileService companyProfileService;

    public LegalPolicy readCurrentPolicy() {
        Resource resource = this.resolver.getResource("classpath:legal/lopd." + this.currentPolicyVersion() + ".html");
        String html;
        try {
            html = resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new InfrastructureException("No se pudo leer la política LOPD vigente", exception);
        }

        CompanyProfile company = this.companyProfileService.read();
        if (company == null || !StringUtils.hasText(company.legalName()) || !StringUtils.hasText(company.privacyEmail())
                || !StringUtils.hasText(company.taxId()) || !StringUtils.hasText(company.privacyPolicyUrl())) {
            throw new InfrastructureException("No están disponibles los datos del responsable del tratamiento");
        }

        String[] sections = html.replace("{{LEGAL_NAME}}", HtmlUtils.htmlEscape(company.legalName()))
                .replace("{{PRIVACY_EMAIL}}", HtmlUtils.htmlEscape(company.privacyEmail()))
                .replace("{{TAX_ID}}", HtmlUtils.htmlEscape(company.taxId()))
                .replace("{{PRIVACY_POLICY_URL}}", HtmlUtils.htmlEscape(company.privacyPolicyUrl()))
                .split(SECTION_SEPARATOR, -1);
        if (sections.length != 3 || Arrays.stream(sections).anyMatch(String::isBlank)) {
            throw new InfrastructureException("La política LOPD vigente no contiene las tres secciones requeridas");
        }
        return new LegalPolicy(sections[0].strip(), sections[1].strip(), sections[2].strip());
    }

    public record LegalPolicy(String information, String acceptance, String promotions) {
    }

    public String currentPolicyVersion() {
        try {
            return Arrays.stream(resolver.getResources(LOCATION_PATTERN))
                    .map(Resource::getFilename)
                    .filter(Objects::nonNull)
                    .map(FILE_PATTERN::matcher)
                    .filter(Matcher::matches)
                    .map(m -> m.group(1))
                    .max(Comparator.naturalOrder())
                    .orElseThrow(() -> new IllegalStateException(
                            "No se encontró ningún fichero LOPD en resources/legal/"));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudieron leer las políticas LOPD", e);
        }
    }
}
