package com.brightforth.social.clients;

import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Who a user is, from the auth service. Only the fields the auth service shares with other services. */
@HttpExchange("/internal/users")
public interface AuthClient {
    @GetExchange("/{id}")
    Map<String, Object> user(@PathVariable String id);
}
