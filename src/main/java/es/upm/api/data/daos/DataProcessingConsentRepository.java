package es.upm.api.data.daos;

import es.upm.api.data.entities.DataProcessingConsent;
import es.upm.api.data.entities.User;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DataProcessingConsentRepository extends MongoRepository<DataProcessingConsent, UUID> {
    Optional<DataProcessingConsent> findFirstBySignerOrderBySignatureAtDesc(User signer);

    List<DataProcessingConsent> findByMobileIn(List<String> mobiles);
}
