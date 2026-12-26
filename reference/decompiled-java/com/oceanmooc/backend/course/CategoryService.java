package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.dto.CategoryCreateRequest;
import com.oceanmooc.backend.course.dto.CategoryOrderRequest;
import com.oceanmooc.backend.course.dto.CategoryResponse;
import com.oceanmooc.backend.course.dto.CategoryUpdateRequest;
import com.oceanmooc.backend.course.dto.PageResponse;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {
   private final CategoryRepository categoryRepository;
   private final CourseRepository courseRepository;

   @Transactional(
      readOnly = true
   )
   public PageResponse<CategoryResponse> list(int page, int size) {
      CourseValidation.validatePage(page, size);
      Pageable pageable = PageRequest.of(page, size, Sort.by(new Sort.Order[]{Order.asc("parentId"), Order.asc("sortOrder"), Order.asc("id")}));
      Page<Category> result = this.categoryRepository.findAll(pageable);
      return PageResponse.<CategoryResponse>of(result.getContent().stream().map(this::toResponse).toList(), result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<CategoryResponse> listEnabled(int page, int size) {
      CourseValidation.validatePage(page, size);
      Pageable pageable = PageRequest.of(page, size, Sort.by(new Sort.Order[]{Order.asc("parentId"), Order.asc("sortOrder"), Order.asc("id")}));
      Page<Category> result = this.categoryRepository.findByEnabledTrue(pageable);
      return PageResponse.<CategoryResponse>of(result.getContent().stream().map(this::toResponse).toList(), result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
   }

   @Transactional
   public CategoryResponse create(CategoryCreateRequest request) {
      String name = CourseValidation.requireText(request.name(), "name", 64);
      Category parent = null;
      if (request.parentId() != null) {
         parent = (Category)this.categoryRepository.findById(request.parentId()).orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "parentId: category not found"));
         if (parent.getParentId() != null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "parentId: category hierarchy supports at most two levels");
         }

         if (this.categoryRepository.existsByParentIdAndNameIgnoreCase(parent.getId(), name)) {
            throw new BusinessException(ErrorCode.CATEGORY_NAME_TAKEN, "name: already exists under the same parent");
         }
      } else if (this.categoryRepository.existsByParentIdIsNullAndNameIgnoreCase(name)) {
         throw new BusinessException(ErrorCode.CATEGORY_NAME_TAKEN, "name: already exists under the same parent");
      }

      List<Category> siblings = this.siblings(request.parentId());
      int sortOrder;
      if (request.sortOrder() != null) {
         if (request.sortOrder() < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sortOrder: must be non-negative");
         }

         boolean taken = siblings.stream().anyMatch((c) -> c.getSortOrder().equals(request.sortOrder()));
         if (taken) {
            throw new BusinessException(ErrorCode.ORDER_CONFLICT, "sortOrder: already used by a sibling category");
         }

         sortOrder = request.sortOrder();
      } else {
         sortOrder = siblings.stream().mapToInt(Category::getSortOrder).max().orElse(-1) + 1;
      }

      Category category = Category.builder().name(name).parentId(request.parentId()).sortOrder(sortOrder).enabled(true).build();
      return this.toResponse((Category)this.categoryRepository.saveAndFlush(category));
   }

   @Transactional
   public CategoryResponse update(Long id, CategoryUpdateRequest request) {
      Category category = (Category)this.categoryRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Category not found"));
      if (request.name() != null) {
         String name = CourseValidation.requireText(request.name(), "name", 64);
         boolean duplicate = category.getParentId() == null ? this.categoryRepository.findFirstByParentIdIsNullAndNameIgnoreCase(name).filter((existing) -> !existing.getId().equals(id)).isPresent() : this.categoryRepository.existsByParentIdAndNameIgnoreCase(category.getParentId(), name) && !name.equalsIgnoreCase(category.getName());
         if (duplicate) {
            throw new BusinessException(ErrorCode.CATEGORY_NAME_TAKEN, "name: already exists under the same parent");
         }

         category.setName(name);
      }

      if (request.enabled() != null) {
         category.setEnabled(request.enabled());
      }

      category.setUpdatedAt(Instant.now());
      return this.toResponse((Category)this.categoryRepository.saveAndFlush(category));
   }

   @Transactional
   public List<CategoryResponse> reorder(CategoryOrderRequest request) {
      if (request.parentId() != null && !this.categoryRepository.existsById(request.parentId())) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "parentId: category not found");
      } else {
         List<Category> siblings = this.siblings(request.parentId());
         Set<Long> existingIds = new HashSet();
         siblings.forEach((categoryx) -> existingIds.add(categoryx.getId()));
         Set<Long> requestedIds = new HashSet();

         for(Long id : request.ids()) {
            if (id == null || !requestedIds.add(id)) {
               throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: duplicate or null id");
            }
         }

         if (!requestedIds.equals(existingIds)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: must contain exactly every sibling category once");
         } else {
            int tempBase = siblings.stream().mapToInt(Category::getSortOrder).max().orElse(-1) + siblings.size() + 10;
            Instant now = Instant.now();
            List<Category> sortedById = siblings.stream().sorted(Comparator.comparing(Category::getId)).toList();
            Map<Long, Integer> finalOrder = new HashMap();

            for(int i = 0; i < request.ids().size(); ++i) {
               finalOrder.put((Long)request.ids().get(i), i);
            }

            for(int i = 0; i < sortedById.size(); ++i) {
               Category category = (Category)sortedById.get(i);
               category.setSortOrder(tempBase + i);
               category.setUpdatedAt(now);
            }

            this.categoryRepository.saveAllAndFlush(sortedById);

            for(Category category : sortedById) {
               category.setSortOrder((Integer)finalOrder.get(category.getId()));
               category.setUpdatedAt(now);
            }

            this.categoryRepository.saveAllAndFlush(sortedById);
            Map<Long, Category> reloaded = new HashMap();
            this.categoryRepository.findAllById(request.ids()).forEach((c) -> reloaded.put(c.getId(), c));
            Stream var10000 = request.ids().stream();
            Objects.requireNonNull(reloaded);
            return var10000.map(reloaded::get).map(this::toResponse).toList();
         }
      }
   }

   @Transactional
   public void delete(Long id) {
      Category category = (Category)this.categoryRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Category not found"));
      if (this.categoryRepository.existsByParentId(id)) {
         throw new BusinessException(ErrorCode.CATEGORY_IN_USE, "Category has child categories and cannot be deleted");
      } else if (this.courseRepository.existsByCategoryId(id)) {
         throw new BusinessException(ErrorCode.CATEGORY_IN_USE, "Category is referenced by courses and cannot be deleted");
      } else {
         this.categoryRepository.delete(category);
         this.categoryRepository.flush();
      }
   }

   private List<Category> siblings(Long parentId) {
      return parentId == null ? this.categoryRepository.findByParentIdIsNullOrderBySortOrderAscIdAsc() : this.categoryRepository.findByParentIdOrderBySortOrderAscIdAsc(parentId);
   }

   private CategoryResponse toResponse(Category category) {
      return new CategoryResponse(category.getId(), category.getName(), category.getParentId(), category.getSortOrder(), category.isEnabled(), category.getCreatedAt(), category.getUpdatedAt());
   }

   @Generated
   public CategoryService(final CategoryRepository categoryRepository, final CourseRepository courseRepository) {
      this.categoryRepository = categoryRepository;
      this.courseRepository = courseRepository;
   }
}
