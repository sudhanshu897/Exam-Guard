package com.examguard.cbt.repository;

import com.examguard.cbt.model.ViolationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ViolationRecordRepository extends JpaRepository<ViolationRecord, Long> {
}
