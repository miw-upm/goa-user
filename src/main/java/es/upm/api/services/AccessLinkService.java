package es.upm.api.services;

import es.upm.api.data.daos.AccessLinkRepository;
import es.upm.api.data.daos.UserRepository;
import es.upm.api.data.entities.AccessLink;
import es.upm.api.data.entities.User;
import es.upm.api.infrastructure.support.HashService;
import es.upm.api.services.criteria.AccessLinkFindCriteria;
import es.upm.miw.base64url.Base64UrlGenerator;
import es.upm.miw.exception.ClientBusinessException;
import es.upm.miw.exception.NotFoundException;
import es.upm.miw.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static es.upm.api.data.entities.Role.CUSTOMER;

@RequiredArgsConstructor
@Service
public class AccessLinkService {
    public static final int TOKEN_DURATION_DAYS = 7;
    public static final int TOKEN_USAGE_LIMIT = 15;
    public static final int CUSTOM_EXPIRATION_USAGE_LIMIT = 100;

    private final UserRepository userRepository;
    private final AccessLinkRepository accessLinkRepository;
    private final HashService hashService;

    public AccessLinkCreationResult create(String mobile, String scope, UUID documentId, LocalDateTime expiresAt) {
        User user = this.userRepository.findByMobile(mobile)
                .orElseThrow(() -> new NotFoundException("User not found: " + mobile));
        return this.create(user, scope, documentId, expiresAt);
    }

    AccessLinkCreationResult createForUser(UUID userId, String scope) {
        User user = this.userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
        return this.create(user, scope, null, null);
    }

    private AccessLinkCreationResult create(User user, String scope, UUID documentId, LocalDateTime expiresAt) {
        LocalDateTime now = LocalDateTime.now();
        int usageLimit = expiresAt == null ? TOKEN_USAGE_LIMIT : CUSTOM_EXPIRATION_USAGE_LIMIT;

        if (expiresAt == null) {
            expiresAt = now.plusDays(TOKEN_DURATION_DAYS);
        }
        if (!CUSTOMER.equals(user.getRole())) {
            throw new ClientBusinessException("Sólo se pueden crear enlaces a los clientes");
        }
        String token = Base64UrlGenerator.token();
        AccessLink accessLink = AccessLink.builder()
                .id(UUID.randomUUID())
                .urlId(Base64UrlGenerator.encode())
                .user(user)
                .token(this.hashService.hash(token))
                .createdAt(now)
                .expiresAt(expiresAt)
                .remainingUses(usageLimit)
                .scope(scope)
                .documentId(documentId).build();
        AccessLink saved = this.accessLinkRepository.save(accessLink);
        return new AccessLinkCreationResult(saved, token);
    }

    public AccessLink read(UUID id) {
        return this.accessLinkRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("The id don't exist: " + id));
    }

    public long deleteExpired() {
        return accessLinkRepository.deleteByExpiresAtBefore(LocalDateTime.now());
    }

    public void delete(UUID id) {
        accessLinkRepository.deleteById(id);
    }

    public Stream<AccessLink> find(AccessLinkFindCriteria criteria) {
        if (criteria.all()) {
            return this.accessLinkRepository.findAllByOrderByCreatedAtDesc().stream();
        }
        List<UUID> ids = List.of();
        String client = criteria.getClient();
        if (client != null && !client.isBlank()) {
            ids = this.userRepository.findCustomersByText(client, List.of(CUSTOMER)).stream().map(User::getId).toList();
            if (ids.isEmpty()) {
                return Stream.empty();
            }
        }
        return Boolean.FALSE.equals(criteria.getExpired())
                ? this.accessLinkRepository.findUnexpiredByUserIdsAndScope(ids, criteria.getScope()).stream()
                : this.accessLinkRepository.findExpiredUnusedByUserIdsAndScope(ids, criteria.getScope()).stream();
    }

    public AccessLink consumeToken(String scope, String urlId, String token) {
        AccessLink accessLink = this.accessLinkRepository.findByUrlId(urlId).orElseThrow(
                () -> new UnauthorizedException("Unauthorized. Access Link Not Found"));
        this.hashService.assertMatches(token, accessLink.getToken());
        accessLink.use(scope);
        return this.accessLinkRepository.save(accessLink);
    }

}
