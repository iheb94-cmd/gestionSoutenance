package com.example.gestionsoutenance.repository;

import com.example.gestionsoutenance.entity.AuthLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthLogRepository extends JpaRepository<AuthLog, Long> {
}