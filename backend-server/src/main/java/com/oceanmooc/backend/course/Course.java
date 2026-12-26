package com.oceanmooc.backend.course;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "course")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "course_name", nullable = false, length = 120)
    private String courseName;

    @Column(name = "cover_url", length = 512)
    private String coverUrl;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CourseStatus status;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "ever_published", nullable = false)
    private boolean everPublished;

    @Column(name = "first_published_at")
    private Instant firstPublishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (status == null) {
            status = CourseStatus.DRAFT;
        }
        if (version == null) {
            version = 0L;
        }
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        markPublishedIfNeeded();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
        markPublishedIfNeeded();
    }

    /**
     * The first transition to PUBLISHED permanently marks the course, which
     * freezes its structure and video set/durations in later DRAFT revisions.
     */
    void markPublishedIfNeeded() {
        if (status == CourseStatus.PUBLISHED && !everPublished) {
            everPublished = true;
            if (firstPublishedAt == null) {
                firstPublishedAt = updatedAt;
            }
        }
    }

    public void touch() {
        updatedAt = Instant.now();
    }

    public boolean isStructureFrozen() {
        return everPublished || status == CourseStatus.PUBLISHED;
    }
}
