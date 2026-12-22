package com.example.expense_tracker.repository;

import com.example.expense_tracker.model.Settlement;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {
    @EntityGraph(attributePaths = {"fromUser", "toUser"})
    List<Settlement> findByGroupIdOrderByCreatedAtDesc(Long groupId);
}
