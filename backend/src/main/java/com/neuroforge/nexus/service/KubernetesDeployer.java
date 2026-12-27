package com.neuroforge.nexus.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.net.ssl.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Map;

@Component
@ConditionalOnProperty(name="app.kubernetes.enabled",havingValue="true")
public class KubernetesDeployer {
    private final ObjectMapper mapper;
    private final String base,namespace,repository;
    private final HttpClient http;
    private final Path token=Path.of("/var/run/secrets/kubernetes.io/serviceaccount/token");
    public KubernetesDeployer(ObjectMapper mapper,@Value("${app.kubernetes.namespace:neuroforge}") String namespace,
                               @Value("${app.kubernetes.image-repository:}") String repository) throws Exception {
        this.mapper=mapper;this.namespace=namespace;this.repository=repository;
        if(repository.isBlank()) throw new IllegalStateException("Kubernetes image repository is required");
        String host=System.getenv("KUBERNETES_SERVICE_HOST"),port=System.getenv("KUBERNETES_SERVICE_PORT_HTTPS");
        if(host==null) throw new IllegalStateException("Kubernetes service host is unavailable");
        base="https://"+(host.contains(":")?"["+host+"]":host)+":"+(port==null?"443":port);
        var factory=CertificateFactory.getInstance("X.509");
        var store=KeyStore.getInstance(KeyStore.getDefaultType());store.load(null,null);
        try(var in=Files.newInputStream(token.resolveSibling("ca.crt"))){
            int i=0;for(var cert:factory.generateCertificates(in)) store.setCertificateEntry("ca"+(i++),cert);
        }
        var tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tm.init(store);
        var ssl=SSLContext.getInstance("TLS");ssl.init(null,tm.getTrustManagers(),null);
        http=HttpClient.newBuilder().sslContext(ssl).connectTimeout(Duration.ofSeconds(5)).build();
    }
    private JsonNode request(String method,String path,Object body,String contentType) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(15))
            .header("Authorization","Bearer "+Files.readString(token).trim()).header("Accept","application/json");
        if(body==null) builder.GET();
        else builder.header("Content-Type",contentType).method(method,HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        var response=http.send(builder.build(),HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()<200 || response.statusCode()>=300)
            throw new IllegalStateException("Kubernetes API returned HTTP "+response.statusCode());
        return mapper.readTree(response.body());
    }
    private String deployment(String slot){
        if(!slot.equals("BLUE")&&!slot.equals("GREEN")) throw new IllegalArgumentException("Invalid slot");
        return "/apis/apps/v1/namespaces/"+namespace+"/deployments/nexus-"+slot.toLowerCase(java.util.Locale.ROOT);
    }
    public void prepare(String slot,String version){
        if(!version.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,39}")) throw new IllegalArgumentException("Invalid image tag");
        try {
            String path=deployment(slot);
            var body=Map.of("spec",Map.of("template",Map.of("spec",Map.of("containers",
                java.util.List.of(Map.of("name","backend","image",repository+":"+version))))));
            request("PATCH",path,body,"application/strategic-merge-patch+json");
            for(int i=0;i<60;i++){
                var d=request("GET",path,null,null);
                int desired=d.path("spec").path("replicas").asInt(1);
                var status=d.path("status");
                if(desired>0 && status.path("observedGeneration").asLong()>=d.path("metadata").path("generation").asLong()
                   && status.path("updatedReplicas").asInt()>=desired && status.path("availableReplicas").asInt()>=desired) return;
                Thread.sleep(2000);
            }
            throw new IllegalStateException("Kubernetes rollout timed out");
        } catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("Rollout interrupted",e);}
          catch(Exception e){throw new IllegalStateException("Kubernetes rollout failed",e);}
    }
    private boolean readyForVersion(JsonNode d, String version) {
        int desired=d.path("spec").path("replicas").asInt(1);
        var status=d.path("status");
        boolean image=false;
        for (var c : d.path("spec").path("template").path("spec").path("containers")) {
            if ("backend".equals(c.path("name").asText()) && (repository+":"+version).equals(c.path("image").asText())) image=true;
        }
        return image && desired>0 && status.path("observedGeneration").asLong()>=d.path("metadata").path("generation").asLong()
            && status.path("updatedReplicas").asInt()>=desired && status.path("availableReplicas").asInt()>=desired;
    }
    public boolean activeHealthy(String slot, String version) {
        try {
            var service=request("GET","/api/v1/namespaces/"+namespace+"/services/nexus",null,null);
            return slot.equalsIgnoreCase(service.path("spec").path("selector").path("slot").asText())
                && readyForVersion(request("GET",deployment(slot),null,null),version);
        } catch (Exception e) { return false; }
    }
    private void select(String slot) throws Exception {
        request("PATCH","/api/v1/namespaces/"+namespace+"/services/nexus",
            Map.of("spec",Map.of("selector",Map.of("app","nexus","slot",slot))),
            "application/merge-patch+json");
    }
    public void switchTo(String slot, String version) {
        String previous=null;
        boolean switched=false;
        try {
            if (!readyForVersion(request("GET",deployment(slot),null,null),version))
                throw new IllegalStateException("Target slot is unavailable or has a different image");
            var service=request("GET","/api/v1/namespaces/"+namespace+"/services/nexus",null,null);
            previous=service.path("spec").path("selector").path("slot").asText();
            if (!previous.equals("blue") && !previous.equals("green")) throw new IllegalStateException("Unknown active slot");
            if (previous.equalsIgnoreCase(slot)) throw new IllegalStateException("Target is already active in Kubernetes");
            select(slot.toLowerCase(java.util.Locale.ROOT));
            switched=true;
            for (int i=0;i<5;i++) {
                Thread.sleep(2000);
                if (!activeHealthy(slot,version)) throw new IllegalStateException("Post-switch health check failed");
            }
        } catch(Exception e) {
            if (switched && previous!=null) {
                try { select(previous); }
                catch(Exception rollback) { e.addSuppressed(rollback); }
            }
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("Kubernetes traffic switch failed; inspect the service selector and deployment state",e);
        }
    }
}
