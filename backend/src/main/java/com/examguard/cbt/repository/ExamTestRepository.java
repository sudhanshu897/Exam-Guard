package com.examguard.cbt.repository;

import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExamTestRepository extends JpaRepository<ExamTest, Long> {
    List<ExamTest> findByActiveTrueOrderByCreatedAtDesc();
    List<ExamTest> findByCreatedByOrderByCreatedAtDesc(User createdBy);
    List<ExamTest> findByCreatedByGuestIdOrderByCreatedAtDesc(String guestId);
    List<ExamTest> findByCategoryIgnoreCaseAndActiveTrue(String category);
}
