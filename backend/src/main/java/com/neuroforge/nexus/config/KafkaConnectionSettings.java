package com.neuroforge.nexus.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.HashMap;
import java.util.Map;

/** Shared transport settings for the event producer and consumer. */
@Component
public class KafkaConnectionSettings {
    @Value("${spring.kafka.bootstrap-servers}") private String servers;
    @Value("${app.kafka.security-protocol:PLAINTEXT}") private String protocol;
    @Value("${app.kafka.sasl-mechanism:}") private String mechanism;
    @Value("${app.kafka.sasl-jaas-config:}") private String jaas;
    @Value("${app.kafka.ssl-truststore-location:}") private String truststore;
    @Value("${app.kafka.ssl-truststore-password:}") private String truststorePassword;

    public Map<String,Object> properties() {
        Map<String,Object> p = new HashMap<>();
        p.put("bootstrap.servers", servers);
        p.put("security.protocol", protocol);
        if (!mechanism.isBlank()) p.put("sasl.mechanism", mechanism);
        if (!jaas.isBlank()) p.put("sasl.jaas.config", jaas);
        if (!truststore.isBlank()) p.put("ssl.truststore.location", truststore);
        if (!truststorePassword.isBlank()) p.put("ssl.truststore.password", truststorePassword);
        return p;
    }
}
