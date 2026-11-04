package com.instakill.post.application;

import com.instakill.api.rest.AnalyticsResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private final JdbcTemplate jdbcTemplate;

    public AnalyticsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AnalyticsResponse getUserAnalytics(UUID userId) {
        String userIdStr = userId.toString();

        String weeklySql = """
            SELECT strftime('%Y-%W', datetime(created_at / 1000, 'unixepoch')) AS week,
                   COUNT(id) AS total_posts,
                   SUM(like_count) AS total_likes,
                   SUM(comment_count) AS total_comments
            FROM posts
            WHERE author_id = ?
            GROUP BY week
            ORDER BY week DESC
            """;
        List<Map<String, Object>> weeklyStats = jdbcTemplate.queryForList(weeklySql, userIdStr);

        String topPostsSql = """
            SELECT id, content, (like_count + comment_count) AS engagement
            FROM posts
            WHERE author_id = ?
            ORDER BY engagement DESC
            LIMIT 5
            """;
        List<Map<String, Object>> topPosts = jdbcTemplate.queryForList(topPostsSql, userIdStr);

        String ratioSql = """
            SELECT CAST(SUM(like_count) AS REAL) / NULLIF(SUM(comment_count), 0)
            FROM posts
            WHERE author_id = ?
            """;
        Double ratio = jdbcTemplate.queryForObject(ratioSql, Double.class, userIdStr);

        String mediaSql = """
            SELECT CASE 
                     WHEN image_url LIKE '%.mp4' OR image_url LIKE '%.mov' THEN 'Video'
                     WHEN image_url IS NOT NULL AND image_url != '' THEN 'Photo'
                     ELSE 'Text Only' 
                   END AS media_type,
                   AVG(like_count) AS avg_likes
            FROM posts
            WHERE author_id = ?
            GROUP BY media_type
            """;
        List<Map<String, Object>> avgLikes = jdbcTemplate.queryForList(mediaSql, userIdStr);

        String rankSql = """
            WITH UserEng AS (
                SELECT author_id, AVG(like_count + comment_count) as avg_eng
                FROM posts
                GROUP BY author_id
            ),
            RankedUsers AS (
                SELECT author_id, PERCENT_RANK() OVER (ORDER BY avg_eng DESC) as rank_pct
                FROM UserEng
            )
            SELECT rank_pct FROM RankedUsers WHERE author_id = ?
            """;
        Double rankPct = jdbcTemplate.queryForObject(rankSql, Double.class, userIdStr);
        Double topXPercent = rankPct != null ? rankPct * 100 : 0.0;

        return new AnalyticsResponse(weeklyStats, topPosts, ratio != null ? ratio : 0.0, avgLikes, topXPercent);
    }
}