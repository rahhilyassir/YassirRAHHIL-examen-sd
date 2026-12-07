package ma.enset.banking.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Public routes only. Internal projection-maintenance endpoints are deliberately not
 * exposed through the gateway. Service discovery resolves the lb:// URIs via Eureka.
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator bankingRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("beneficiary-service", route -> route
                        .path("/api/beneficiaries/**")
                        .uri("lb://BENEFICIARY-SERVICE"))
                .route("transfer-service", route -> route
                        .path("/api/transfers/**")
                        .uri("lb://TRANSFER-SERVICE"))
                .route("chatbot-api", route -> route
                        .path("/api/chat/**")
                        .uri("lb://CHAT-BOT-SERVICE"))
                .route("chatbot-mcp", route -> route
                        .path("/mcp", "/mcp/**")
                        .uri("lb://CHAT-BOT-SERVICE"))
                .build();
    }
}
