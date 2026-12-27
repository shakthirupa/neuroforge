package com.neuroforge.nexus.service;
import com.neuroforge.nexus.entity.AvailabilitySample;
import com.neuroforge.nexus.repository.AvailabilitySampleRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class AvailabilityMonitor {
    private final AvailabilitySampleRepository samples;
    private final DbProbe db;
    @org.springframework.beans.factory.annotation.Value("${app.jobs.ops:true}") private boolean enabled;
    public AvailabilityMonitor(AvailabilitySampleRepository samples, DbProbe db){this.samples=samples;this.db=db;}
    @Scheduled(fixedRate=30000, initialDelay=5000)
    public void sample() { if (!enabled) return; samples.save(new AvailabilitySample(Instant.now(),db.ping().up())); }
    @Scheduled(cron="0 10 3 * * *")
    @Transactional
    public void prune(){if (!enabled) return; samples.deleteBySampledAtBefore(Instant.now().minus(Duration.ofDays(30)));}
    public record Availability(Double percent, double goalPercent, long observedSeconds, long downtimeSeconds, Instant checkedAt) {}
    @Transactional(readOnly=true)
    public Availability lastDay(){
        Instant now=Instant.now(), cutoff=now.minus(Duration.ofHours(24));
        var rows=new ArrayList<AvailabilitySample>();
        samples.findFirstBySampledAtLessThanEqualOrderBySampledAtDesc(cutoff).ifPresent(rows::add);
        rows.addAll(samples.findBySampledAtAfterOrderBySampledAtAsc(cutoff));
        if(rows.isEmpty()) return new Availability(null,99.99,0,0,now);
        long total=0, up=0;
        for(int i=0;i<rows.size();i++){
            var row=rows.get(i);
            Instant start=row.getSampledAt().isBefore(cutoff)?cutoff:row.getSampledAt();
            Instant end=i+1<rows.size()?rows.get(i+1).getSampledAt():now;
            long seconds=Math.max(0,Duration.between(start,end).getSeconds());
            total+=seconds;
            // Missing heartbeats beyond the sampling tolerance count as downtime.
            if(row.isUp()) up+=seconds<=45?seconds:Math.min(30,seconds);
        }
        return new Availability(total==0?null:Math.round(up*10000.0/total)/100.0,99.99,total,total-up,now);
    }
}
