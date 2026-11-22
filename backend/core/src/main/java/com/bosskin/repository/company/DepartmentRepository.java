package com.bosskin.repository.company;

import com.bosskin.entity.company.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    List<Department> findByCompanyIdAndParentIsNullOrderByName(Long companyId);
    List<Department> findByCompanyIdOrderByLevelAscNameAsc(Long companyId);
    List<Department> findByParentIdIn(Collection<Long> parentIds);
    List<Department> findByParentIdInAndCompanyId(Collection<Long> parentIds, Long companyId);
    Optional<Department> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Department> findByCodeAndCompanyId(String code, Long companyId);
    Optional<Department> findFirstByCompanyIdAndUnassignedTrue(Long companyId);
    boolean existsByCodeAndCompanyId(String code, Long companyId);
    boolean existsByCodeAndCompanyIdAndIdNot(String code, Long companyId, Long id);
    long countByParentIdAndCompanyId(Long parentId, Long companyId);

    /** Tên phòng ban kể cả đã xoá mềm (SQL thuần nên không dính bộ lọc xoá mềm của entity) — để lịch sử còn hiện được tên. */
    @Query(value = "SELECT name FROM departments WHERE id = :id", nativeQuery = true)
    Optional<String> findNameIncludingDeleted(@Param("id") Long id);

    /** Soft-delete trực tiếp bằng SQL — bypass Hibernate cache, dùng khi xóa nhiều record cùng lúc. */
    @Modifying
    @Query("UPDATE Department d SET d.deleted = true WHERE d.id IN :ids")
    void softDeleteByIds(@Param("ids") Collection<Long> ids);

    /** Tách parent cho các phòng con — dùng trước khi soft-delete parent. */
    @Modifying
    @Query(value = "UPDATE departments SET parent_id = NULL, level = 0 WHERE parent_id IN :parentIds AND deleted = 0", nativeQuery = true)
    void detachChildrenOfParents(@Param("parentIds") Collection<Long> parentIds);
}
