package com.oceanmooc.backend.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
   Page<Category> findAll(Pageable pageable);

   Page<Category> findByEnabledTrue(Pageable pageable);

   List<Category> findByEnabledTrueOrderBySortOrderAscIdAsc();

   List<Category> findByParentIdIsNullOrderBySortOrderAscIdAsc();

   List<Category> findByParentIdOrderBySortOrderAscIdAsc(Long parentId);

   boolean existsByParentId(Long parentId);

   boolean existsByParentIdIsNullAndNameIgnoreCase(String name);

   boolean existsByParentIdAndNameIgnoreCase(Long parentId, String name);

   Optional<Category> findFirstByParentIdIsNullAndNameIgnoreCase(String name);
}
