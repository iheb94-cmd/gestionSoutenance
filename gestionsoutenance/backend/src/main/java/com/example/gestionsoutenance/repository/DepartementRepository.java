package com.example.gestionsoutenance.repository;

import com.example.gestionsoutenance.entity.Departement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartementRepository extends JpaRepository<Departement, Long> {
}