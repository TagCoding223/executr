package com.executr.repository;

import com.executr.entity.TestCase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {
    List<TestCase> findByProblemIdAndIsSampleTrue(Long problemId);
    List<TestCase> findByProblemId(Long problemId);
}