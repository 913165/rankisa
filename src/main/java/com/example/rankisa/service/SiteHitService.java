package com.example.rankisa.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SiteHitService {
    private static final long LAST_48_HOURS_MILLIS = 48L * 60 * 60 * 1000;
    private final JdbcTemplate jdbcTemplate;

    public SiteHitService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void recordHit() {
        jdbcTemplate.update("INSERT INTO site_page_hits (hit_at) VALUES (?)", System.currentTimeMillis());
    }

    public HitCounts counts() {
        long now = System.currentTimeMillis();
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM site_page_hits", Long.class);
        Long recent = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM site_page_hits WHERE hit_at >= ?", Long.class, now - LAST_48_HOURS_MILLIS);
        return new HitCounts(total == null ? 0 : total, recent == null ? 0 : recent);
    }

    public record HitCounts(long total, long last48Hours) {
    }
}
