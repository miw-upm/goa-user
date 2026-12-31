package es.upm.api.services;

import es.upm.api.data.daos.DataProcessingConsentRepository;
import es.upm.api.data.daos.UserRepository;
import es.upm.api.data.entities.Role;
import es.upm.api.data.entities.User;
import es.upm.api.infrastructure.clients.support.GoaSupportClient;
import es.upm.api.infrastructure.support.LegalPolicyService;
import es.upm.api.infrastructure.support.ProfileUpdatedEmailTemplateService;
import es.upm.miw.mail.Email;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class EditProfileConsentIT {
    private static final String MOBILE = "611998877";
    @Autowired
    private UserService users;
    @Autowired
    private UserRepository repository;
    @Autowired
    private DataProcessingConsentRepository consents;
    @MockitoBean
    private LegalPolicyService policy;
    @MockitoBean
    private ProfileUpdatedEmailTemplateService template;
    @MockitoBean
    private GoaSupportClient support;

    @Test
    void onlyRecordsAndNotifiesFirstAcceptanceOrChanges() {
        when(policy.currentPolicyVersion()).thenReturn("2026-01-01");
        when(template.buildHtmlEmail(any(), any(), any(), any())).thenReturn(Email.builder().build());
        User customer = repository.save(User.builder().id(UUID.randomUUID()).mobile(MOBILE)
                .firstName("Ana").role(Role.CUSTOMER).active(true).build());
        var link = users.createEditProfileLink(customer.getId());
        submit(link, null, false, 1);
        submit(link, null, false, 1);
        submit(link, "Madrid", false, 2);
        submit(link, "Madrid", true, 3);
        submit(link, "Madrid", true, 3);
        submit(link, "Madrid", false, 4);
        when(policy.currentPolicyVersion()).thenReturn("2026-02-01");
        submit(link, "Madrid", false, 5);
        submit(link, "Madrid", false, 5);
    }

    private void submit(AccessLinkCreationResult link, String city, boolean promotions, int expected) {
        var profile = User.builder().mobile(MOBILE).firstName("Ana").city(city).build();
        users.updateByUrlIdWithToken(UserService.SCOPE_EDIT_PROFILE, link.accessLink().getUrlId(), link.token(),
                profile, true, promotions, null);
        assertThat(consents.findByMobileIn(List.of(MOBILE))).hasSize(expected);
        verify(support, times(expected)).sendHtml(any(Email.class));
    }
}
