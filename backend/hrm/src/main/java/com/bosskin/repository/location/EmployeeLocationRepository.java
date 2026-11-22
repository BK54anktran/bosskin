package com.bosskin.repository.location;

import com.bosskin.entity.location.EmployeeLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmployeeLocationRepository extends JpaRepository<EmployeeLocation, Long> {
    List<EmployeeLocation> findByEmployeeId(Long employeeId);
    void deleteByEmployeeId(Long employeeId);
}
