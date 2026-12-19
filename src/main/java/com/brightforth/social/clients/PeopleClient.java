package com.brightforth.social.clients;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/** People the auth service can list, nearest to the person asking first. The shared service key is added by {@link HttpClients#internal}. */
@HttpExchange("/internal/people")
public interface PeopleClient {
    @PostExchange(url = "/nearby", contentType = "application/json")
    List<Map<String, Object>> nearby(@RequestBody Map<String, Object> request);
}
