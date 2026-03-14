package com.hifzpath.core.data.repository

import com.hifzpath.core.model.LeaderboardCategory
import com.hifzpath.core.model.LeaderboardMetric
import com.hifzpath.core.model.RankingResult

/**
 * Repository for leaderboard data.
 * Uses composite sort keys for server-side date+value filtering via Firebase RTDB.
 */
interface LeaderboardRepository {

    /**
     * Fetch leaderboard rankings for a given time period and metric.
     * For period queries (DAY/WEEK/MONTH): uses composite key range queries.
     * For ALL_TIME: uses simple orderByChild on the numeric field.
     * Returns a paginated result (top entries) plus the current user's entry.
     */
    suspend fun fetchRankings(
        category: LeaderboardCategory,
        metric: LeaderboardMetric
    ): RankingResult
}
