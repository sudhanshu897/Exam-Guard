package com.examguard.cbt.repository;

import com.examguard.cbt.model.ExamAttempt;
import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExamAttemptRepository extends JpaRepository<ExamAttempt, Long> {

    Optional<ExamAttempt> findByAttemptCode(String attemptCode);

    // Logged-in user history
    List<ExamAttempt> findByStudentOrderBySubmittedAtDesc(User student);

    // Guest history (by cookie)
    List<ExamAttempt> findByGuestIdOrderBySubmittedAtDesc(String guestId);

    List<ExamAttempt> findByTestOrderByTotalScoreDescTimeSpentSecondsAsc(ExamTest test);
    List<ExamAttempt> findByTestOrderBySubmittedAtDesc(ExamTest test);
    List<ExamAttempt> findAllByOrderBySubmittedAtDesc();

    @Query("SELECT a FROM ExamAttempt a WHERE a.status = 'COMPLETED' OR a.status LIKE 'AUTO_SUBMITTED%' ORDER BY a.totalScore DESC, a.accuracy DESC, a.timeSpentSeconds ASC")
    List<ExamAttempt> findGlobalLeaderboard();

    long countByStudent(User student);
    long countByTest(ExamTest test);
}
