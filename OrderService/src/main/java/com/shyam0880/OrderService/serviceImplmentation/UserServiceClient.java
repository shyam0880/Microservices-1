package com.shyam0880.OrderService.serviceImplmentation;

import com.shyam0880.OrderService.exception.UserServiceErrorException;
import com.shyam0880.OrderService.exception.UserServiceUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Component
public class UserServiceClient {

    private final RestClient restClient;

    public UserServiceClient(RestClient.Builder restClientBuilder,
                             @Value("${user-service.base-url}") String userServiceBaseUrl) {
        this.restClient = restClientBuilder.baseUrl(userServiceBaseUrl).build();
    }

    public boolean userExists(Long userId) {
        try {
            Boolean exists = restClient.get()
                    .uri("/api/users/{id}/exists", userId)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                        throw new UserServiceErrorException("User Service returned a client error: " + res.getStatusCode());
                    })
                    .onStatus(HttpStatusCode::is5xxServerError, (req, res) -> {
                        throw new UserServiceErrorException("User Service returned a server error: " + res.getStatusCode());
                    })
                    .body(Boolean.class);
            return Boolean.TRUE.equals(exists);
        } catch (ResourceAccessException e) {
            throw new UserServiceUnavailableException("User Service is unavailable: " + e.getMessage());
        } catch (UserServiceErrorException | UserServiceUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new UserServiceErrorException("User Service encountered an error: " + e.getMessage());
        }
    }
}
