package com.examguard.cbt.controller;

import com.examguard.cbt.dto.leaderboard.LeaderboardEntryDto;
import com.examguard.cbt.service.LeaderboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leaderboard")
@CrossOrigin(origins = "*")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    /**
     * Get global leaderboard of top performers
     */
    @GetMapping("/global")
    public ResponseEntity<List<LeaderboardEntryDto>> getGlobalLeaderboard(
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        return ResponseEntity.ok(leaderboardService.getGlobalLeaderboard(limit));
    }

    /**
     * Get leaderboard for a specific examination
     */
    @GetMapping("/test/{testId}")
    public ResponseEntity<List<LeaderboardEntryDto>> getTestLeaderboard(
            @PathVariable Long testId) {
        return ResponseEntity.ok(leaderboardService.getTestLeaderboard(testId));
    }
}
