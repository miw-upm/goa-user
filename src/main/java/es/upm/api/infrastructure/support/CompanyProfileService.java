package es.upm.api.infrastructure.support;

import es.upm.api.infrastructure.clients.support.GoaSupportClient;
import es.upm.api.infrastructure.clients.support.GoaSupportClient.CompanyProfile;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Log4j2
public class CompanyProfileService {
    private static final Duration CACHE_DURATION = Duration.ofHours(24);

    private final GoaSupportClient goaSupportClient;
    private CompanyProfile profile;
    private Instant expiresAt;

    public synchronized CompanyProfile read() {
        if (this.profile != null && Instant.now().isBefore(this.expiresAt)) {
            return this.profile;
        }

        try {
            CompanyProfile updated = this.goaSupportClient.readCompanyProfile();
            if (updated != null) {
                this.profile = updated;
                this.expiresAt = Instant.now().plus(CACHE_DURATION);
                log.info("Perfil de empresa de goa-support: {}", updated);
            }
        } catch (FeignException | RestClientException exception) {
            log.warn("No se pudo actualizar el perfil de goa-support: {}", exception.getMessage());
        }
        return this.profile;
    }
}
