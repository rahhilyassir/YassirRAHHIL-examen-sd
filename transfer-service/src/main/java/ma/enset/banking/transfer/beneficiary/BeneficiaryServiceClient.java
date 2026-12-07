package ma.enset.banking.transfer.beneficiary;

import ma.enset.banking.common.error.BusinessRuleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Component
public class BeneficiaryServiceClient implements BeneficiaryEligibilityPort {

    private static final Logger log = LoggerFactory.getLogger(BeneficiaryServiceClient.class);

    private final RestClient restClient;

    public BeneficiaryServiceClient(RestClient.Builder builder,
                                    @Value("${banking.clients.beneficiary.base-url:http://beneficiary-service:8081}") String baseUrl,
                                    @Value("${banking.clients.beneficiary.connect-timeout:2s}") Duration connectTimeout,
                                    @Value("${banking.clients.beneficiary.read-timeout:5s}") Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public BeneficiarySnapshot requireEligible(String beneficiaryId, String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw BusinessRuleException.forbidden("TRUSTED_IDENTITY_REQUIRED",
                    "A verified caller token is required for beneficiary lookup.");
        }
        try {
            BeneficiarySnapshot snapshot = restClient.get()
                    .uri("/api/beneficiaries/{id}", beneficiaryId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(BeneficiarySnapshot.class);
            if (snapshot == null) {
                throw BusinessRuleException.unprocessable("BENEFICIARY_LOOKUP_FAILED",
                        "The beneficiary service returned no data.");
            }
            if (!"ACTIVE".equalsIgnoreCase(snapshot.status())) {
                throw BusinessRuleException.unprocessable("BENEFICIARY_INACTIVE",
                        "The beneficiary is inactive and cannot receive transfers.");
            }
            return snapshot;
        } catch (HttpClientErrorException.NotFound ex) {
            throw BusinessRuleException.notFound("BENEFICIARY_NOT_FOUND",
                    "Beneficiary not found or not accessible.");
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden ex) {
            throw BusinessRuleException.forbidden("BENEFICIARY_LOOKUP_FORBIDDEN",
                    "The beneficiary service rejected the caller identity.");
        } catch (RestClientException ex) {
            log.warn("Beneficiary service call failed for beneficiary {}: {}", beneficiaryId, ex.getMessage());
            throw new BusinessRuleException("BENEFICIARY_SERVICE_UNAVAILABLE",
                    "The beneficiary service is currently unavailable; the transfer was not created.",
                    BusinessRuleException.Kind.UNPROCESSABLE, ex);
        }
    }
}
