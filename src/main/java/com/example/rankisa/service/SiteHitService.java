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

    public void recordHit(boolean local) {
        jdbcTemplate.update("INSERT INTO site_page_hits (hit_at, local) VALUES (?, ?)",
                System.currentTimeMillis(), local);
    }

    public HitCounts counts() {
        long since = System.currentTimeMillis() - LAST_48_HOURS_MILLIS;
        return jdbcTemplate.queryForObject(
                "SELECT "
                        + "COUNT(*) FILTER (WHERE local = FALSE), "
                        + "COUNT(*) FILTER (WHERE local = FALSE AND hit_at >= ?), "
                        + "COUNT(*) FILTER (WHERE local = TRUE) "
                        + "FROM site_page_hits",
                (resultSet, rowNumber) -> new HitCounts(
                        resultSet.getLong(1), resultSet.getLong(2), resultSet.getLong(3)),
                since);
    }

    public record HitCounts(long external, long externalLast48Hours, long local) {
    }
}
