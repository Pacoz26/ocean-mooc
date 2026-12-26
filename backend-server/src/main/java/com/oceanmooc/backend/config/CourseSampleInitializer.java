package com.oceanmooc.backend.config;

import java.util.Comparator;
import java.util.List;

import com.oceanmooc.backend.course.Category;
import com.oceanmooc.backend.course.CategoryRepository;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.CourseService;
import com.oceanmooc.backend.course.ResourceStatus;
import com.oceanmooc.backend.course.dto.CourseRequests;
import com.oceanmooc.backend.course.dto.CourseResponses;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Demo-only B3 sample: one complete DRAFT course with two chapters, three
 * videos and one attachment owned by the seeded teacher account. The videos
 * point at the W1-07 local sample media (harness must be running to play).
 */
@Component
@Order(2)
@Profile("(demo | portable) & !mysql")
@ConditionalOnProperty(name = "app.demo.seed-enabled", havingValue = "true")
@RequiredArgsConstructor
public class CourseSampleInitializer implements CommandLineRunner {

    public static final String SAMPLE_COURSE_NAME = "海洋大数据导论（B3 示例）";
    private static final String SAMPLE_MEDIA = "https://localhost:38443/media/sample.mp4";

    private static final Logger log = LoggerFactory.getLogger(CourseSampleInitializer.class);

    private final CourseService courseService;
    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    @Override
    public void run(String... args) {
        User teacher = userRepository.findByUsername("teacher").orElse(null);
        if (teacher == null) {
            return;
        }
        if (courseRepository.existsByOwnerIdAndCourseNameIgnoreCase(
                teacher.getId(),
                SAMPLE_COURSE_NAME
        )) {
            return;
        }

        Category root = findOrCreateRoot("海洋科学");
        Category child = findOrCreateChild("海洋数据", root);

        CourseResponses.Detail detail = courseService.create(
                "teacher",
                new CourseRequests.Create(
                        SAMPLE_COURSE_NAME,
                        "https://example.com/ocean-mooc/b3-sample-cover.png",
                        "B3 完整课程样例：两章节、三视频、一课件，资源状态均为 VALID。",
                        child.getId()
                )
        );
        detail = courseService.createChapter(
                "teacher",
                detail.id(),
                new CourseRequests.ChapterRequest("第一章 海洋数据基础", detail.version())
        );
        Long chapterOne = latestChapterId(detail);
        detail = courseService.createVideo(
                "teacher",
                detail.id(),
                chapterOne,
                new CourseRequests.VideoRequest(
                        "1.1 海洋观测数据采集",
                        SAMPLE_MEDIA + "?video=1",
                        60,
                        ResourceStatus.VALID,
                        detail.version()
                )
        );
        detail = courseService.createVideo(
                "teacher",
                detail.id(),
                chapterOne,
                new CourseRequests.VideoRequest(
                        "1.2 数据质量控制",
                        SAMPLE_MEDIA + "?video=2",
                        60,
                        ResourceStatus.VALID,
                        detail.version()
                )
        );
        detail = courseService.createAttachment(
                "teacher",
                detail.id(),
                chapterOne,
                new CourseRequests.AttachmentRequest(
                        "第一章课堂讲义",
                        "https://example.com/ocean-mooc/sample-notes.pdf",
                        ResourceStatus.VALID,
                        detail.version()
                )
        );
        detail = courseService.createChapter(
                "teacher",
                detail.id(),
                new CourseRequests.ChapterRequest("第二章 海洋数据应用", detail.version())
        );
        Long chapterTwo = latestChapterId(detail);
        courseService.createVideo(
                "teacher",
                detail.id(),
                chapterTwo,
                new CourseRequests.VideoRequest(
                        "2.1 海洋环境数据分析",
                        SAMPLE_MEDIA + "?video=3",
                        60,
                        ResourceStatus.VALID,
                        detail.version()
                )
        );
        log.info("Seeded B3 sample course '{}' for teacher", SAMPLE_COURSE_NAME);
    }

    private Long latestChapterId(CourseResponses.Detail detail) {
        return detail.chapters().stream()
                .max(Comparator.comparingInt(CourseResponses.Chapter::sortOrder))
                .orElseThrow()
                .id();
    }

    private Category findOrCreateRoot(String name) {
        return categoryRepository.findFirstByParentIdIsNullAndNameIgnoreCase(name)
                .orElseGet(() -> categoryRepository.save(Category.builder()
                        .name(name)
                        .parentId(null)
                        .sortOrder(nextRootOrder())
                        .enabled(true)
                        .build()));
    }

    private Category findOrCreateChild(String name, Category parent) {
        List<Category> children =
                categoryRepository.findByParentIdOrderBySortOrderAscIdAsc(parent.getId());
        return children.stream()
                .filter(category -> category.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> categoryRepository.save(Category.builder()
                        .name(name)
                        .parentId(parent.getId())
                        .sortOrder(children.stream().mapToInt(Category::getSortOrder).max().orElse(-1) + 1)
                        .enabled(true)
                        .build()));
    }

    private int nextRootOrder() {
        return categoryRepository.findByParentIdIsNullOrderBySortOrderAscIdAsc().stream()
                .mapToInt(Category::getSortOrder)
                .max()
                .orElse(-1) + 1;
    }
}
