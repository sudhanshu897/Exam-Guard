package com.examguard.cbt.service;

import com.examguard.cbt.dto.leaderboard.LeaderboardEntryDto;
import com.examguard.cbt.model.ExamAttempt;
import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class LeaderboardService {

    private final ExamAttemptRepository attemptRepository;
    private final ExamTestRepository testRepository;

    public LeaderboardService(ExamAttemptRepository attemptRepository,
                              ExamTestRepository testRepository) {
        this.attemptRepository = attemptRepository;
        this.testRepository = testRepository;
    }

    public List<LeaderboardEntryDto> getGlobalLeaderboard(int limit) {
        List<ExamAttempt> attempts = attemptRepository.findGlobalLeaderboard();
        if (limit > 0 && attempts.size() > limit) {
            attempts = attempts.subList(0, limit);
        }
        return mapToLeaderboardEntries(attempts);
    }

    public List<LeaderboardEntryDto> getTestLeaderboard(Long testId) {
        ExamTest test = testRepository.findById(testId)
                .orElseThrow(() -> new IllegalArgumentException("Test not found with id: " + testId));

        List<ExamAttempt> attempts = attemptRepository.findByTestOrderByTotalScoreDescTimeSpentSecondsAsc(test)
                .stream()
                .filter(a -> "COMPLETED".equals(a.getStatus()) || a.getStatus().startsWith("AUTO_SUBMITTED"))
                .collect(Collectors.toList());

        return mapToLeaderboardEntries(attempts);
    }

    private List<LeaderboardEntryDto> mapToLeaderboardEntries(List<ExamAttempt> attempts) {
        List<LeaderboardEntryDto> result = new ArrayList<>();
        int rank = 1;
        for (ExamAttempt a : attempts) {
            LeaderboardEntryDto dto = new LeaderboardEntryDto();
            dto.setRank(rank++);
            dto.setAttemptCode(a.getAttemptCode());
            dto.setStudentName(a.getStudent().getFullName());
            dto.setStudentUsername(a.getStudent().getUsername());
            dto.setTestTitle(a.getTest().getTitle());
            dto.setCategory(a.getTest().getCategory());
            dto.setScore(a.getTotalScore());
            dto.setMaxMarks(a.getMaxMarks());
            dto.setPercentage(a.getPercentage());
            dto.setAccuracy(a.getAccuracy());

            long m = a.getTimeSpentSeconds() / 60;
            long s = a.getTimeSpentSeconds() % 60;
            dto.setTimeSpentFormatted(String.format("%02d:%02d", m, s));

            dto.setTabSwitchCount(a.getTabSwitchCount());
            dto.setIntegrityStatus(a.getIntegrityStatus());
            dto.setSubmittedAt(a.getSubmittedAt());
            result.add(dto);
        }
        return result;
    }
}
