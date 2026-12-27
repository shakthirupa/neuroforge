package com.neuroforge.nexus.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.function.Supplier;

@Component
@ConditionalOnProperty(name="app.redis.enabled",havingValue="true")
public class ReportCache {
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    public ReportCache(StringRedisTemplate redis,ObjectMapper mapper){this.redis=redis;this.mapper=mapper;}
    public ReportingService.Report get(Supplier<ReportingService.Report> loader){
        String key="nexus:operations-report:v1";
        try {
            String value=redis.opsForValue().get(key);
            if(value!=null) return mapper.readValue(value,ReportingService.Report.class);
        } catch(Exception ignored){}
        var report=loader.get();
        try {redis.opsForValue().set(key,mapper.writeValueAsString(report),Duration.ofSeconds(15));}
        catch(Exception ignored){}
        return report;
    }
}
