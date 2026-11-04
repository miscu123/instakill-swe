package com.instakill.api.rest;

import java.util.List;
import java.util.Map;

public class AnalyticsResponse {
    private List<Map<String, Object>> weeklyStats;
    private List<Map<String, Object>> topPosts;
    private Double likeToCommentRatio;
    private List<Map<String, Object>> avgLikesByMediaType;
    private Double topEngagementPercentile;

    public AnalyticsResponse(List<Map<String, Object>> weeklyStats,
                             List<Map<String, Object>> topPosts,
                             Double likeToCommentRatio,
                             List<Map<String, Object>> avgLikesByMediaType,
                             Double topEngagementPercentile) {
        this.weeklyStats = weeklyStats;
        this.topPosts = topPosts;
        this.likeToCommentRatio = likeToCommentRatio;
        this.avgLikesByMediaType = avgLikesByMediaType;
        this.topEngagementPercentile = topEngagementPercentile;
    }

    public List<Map<String, Object>> getWeeklyStats() { return weeklyStats; }
    public List<Map<String, Object>> getTopPosts() { return topPosts; }
    public Double getLikeToCommentRatio() { return likeToCommentRatio; }
    public List<Map<String, Object>> getAvgLikesByMediaType() { return avgLikesByMediaType; }
    public Double getTopEngagementPercentile() { return topEngagementPercentile; }
}