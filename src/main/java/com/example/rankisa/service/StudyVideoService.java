package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class StudyVideoService {
    private static final Set<String> YOUTUBE_HOSTS = Set.of(
            "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "www.youtu.be");
    private final JdbcTemplate jdbcTemplate;
    private final CertificationCatalog catalog;

    public StudyVideoService(JdbcTemplate jdbcTemplate, CertificationCatalog catalog) {
        this.jdbcTemplate = jdbcTemplate;
        this.catalog = catalog;
    }

    public Optional<String> find(String examCode) {
        String normalizedExamCode = catalog.require(examCode).code();
        List<String> urls = jdbcTemplate.query(
                "SELECT youtube_url FROM certification_study_videos WHERE exam_code = ?",
                (resultSet, rowNumber) -> resultSet.getString("youtube_url"),
                normalizedExamCode);
        return urls.stream().findFirst().flatMap(StudyVideoService::readableYoutubeUrl);
    }

    public Map<String, String> all() {
        return jdbcTemplate.query(
                "SELECT exam_code, youtube_url FROM certification_study_videos",
                (resultSet, rowNumber) -> Map.entry(resultSet.getString("exam_code"), resultSet.getString("youtube_url")))
                .stream()
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public void save(String examCode, String youtubeUrl) {
        String normalizedExamCode = catalog.require(examCode).code();
        String normalizedUrl = normalizeYoutubeUrl(youtubeUrl);
        if (normalizedUrl == null) {
            jdbcTemplate.update("DELETE FROM certification_study_videos WHERE exam_code = ?", normalizedExamCode);
            return;
        }
        int updated = jdbcTemplate.update(
                "UPDATE certification_study_videos SET youtube_url = ?, updated_at = ? WHERE exam_code = ?",
                normalizedUrl, System.currentTimeMillis(), normalizedExamCode);
        if (updated == 0) {
            jdbcTemplate.update(
                    "INSERT INTO certification_study_videos (exam_code, youtube_url, updated_at) VALUES (?, ?, ?)",
                    normalizedExamCode, normalizedUrl, System.currentTimeMillis());
        }
    }

    static String normalizeYoutubeUrl(String youtubeUrl) {
        if (youtubeUrl == null || youtubeUrl.isBlank()) {
            return null;
        }
        String trimmed = youtubeUrl.trim();
        if (trimmed.length() > 500) {
            throw new IllegalArgumentException("The YouTube link must be 500 characters or fewer.");
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Enter a YouTube video or playlist link.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        boolean video = (host.equals("youtu.be") || host.equals("www.youtu.be")) && path.length() > 1
                || path.startsWith("/watch") && query.contains("v=")
                || path.startsWith("/embed/") && path.length() > "/embed/".length()
                || path.startsWith("/shorts/") && path.length() > "/shorts/".length()
                || path.startsWith("/live/") && path.length() > "/live/".length()
                || path.startsWith("/playlist") && query.contains("list=");
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null
                || !YOUTUBE_HOSTS.contains(host) || !video) {
            throw new IllegalArgumentException("Enter a YouTube video or playlist link.");
        }
        return trimmed;
    }

    public static String thumbnailUrl(String youtubeUrl) {
        String videoId = videoId(youtubeUrl);
        if (videoId == null) {
            return null;
        }
        return "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg";
    }

    static String videoId(String youtubeUrl) {
        if (youtubeUrl == null || youtubeUrl.isBlank()) {
            return null;
        }
        URI uri;
        try {
            uri = URI.create(youtubeUrl.trim());
        } catch (IllegalArgumentException exception) {
            return null;
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (host.equals("youtu.be") || host.equals("www.youtu.be")) {
            return validVideoId(path.startsWith("/") ? path.substring(1) : path);
        }
        if (path.startsWith("/embed/") || path.startsWith("/shorts/") || path.startsWith("/live/")) {
            int slash = path.indexOf('/', 1);
            return validVideoId(slash < 0 ? "" : path.substring(slash + 1));
        }
        return validVideoId(queryParameter(uri.getRawQuery(), "v"));
    }

    private static String queryParameter(String query, String name) {
        if (query == null || query.isBlank()) {
            return "";
        }
        for (String pair : query.split("&")) {
            int equals = pair.indexOf('=');
            String key = equals < 0 ? pair : pair.substring(0, equals);
            if (name.equals(key)) {
                return equals < 0 ? "" : pair.substring(equals + 1);
            }
        }
        return "";
    }

    private static String validVideoId(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return null;
        }
        int end = rawId.indexOf('/');
        String id = end < 0 ? rawId : rawId.substring(0, end);
        if (id.length() != 11) {
            return null;
        }
        for (int index = 0; index < id.length(); index++) {
            char character = id.charAt(index);
            boolean allowed = character >= 'A' && character <= 'Z'
                    || character >= 'a' && character <= 'z'
                    || character >= '0' && character <= '9'
                    || character == '_' || character == '-';
            if (!allowed) {
                return null;
            }
        }
        return id;
    }

    private static Optional<String> readableYoutubeUrl(String storedUrl) {
        try {
            return Optional.ofNullable(normalizeYoutubeUrl(storedUrl));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
