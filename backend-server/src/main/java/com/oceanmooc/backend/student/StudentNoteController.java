package com.oceanmooc.backend.student;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.student.dto.NoteRequests;
import com.oceanmooc.backend.student.dto.NoteResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/student/notes")
@RequiredArgsConstructor
public class StudentNoteController {

    private final StudentNoteService noteService;

    @GetMapping
    public ApiResponse<PageResponse<NoteResponses.NoteView>> list(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam Long courseId,
            @RequestParam(required = false) Long videoId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(noteService.list(
                user.getUsername(),
                courseId,
                videoId,
                keyword,
                page,
                size
        ));
    }

    @PostMapping
    public ApiResponse<NoteResponses.NoteView> create(
            @AuthenticationPrincipal UserDetails user,
            @RequestBody NoteRequests.Create request
    ) {
        return ApiResponse.ok(noteService.create(user.getUsername(), request));
    }

    @GetMapping("/by-request/{requestId}")
    public ApiResponse<NoteResponses.NoteView> getByRequest(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable String requestId
    ) {
        return ApiResponse.ok(noteService.getByRequest(user.getUsername(), requestId));
    }

    @GetMapping("/{noteId}")
    public ApiResponse<NoteResponses.NoteView> get(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long noteId
    ) {
        return ApiResponse.ok(noteService.get(user.getUsername(), noteId));
    }

    @PutMapping("/{noteId}")
    public ApiResponse<NoteResponses.NoteView> update(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long noteId,
            @RequestBody NoteRequests.Update request
    ) {
        return ApiResponse.ok(noteService.update(user.getUsername(), noteId, request));
    }

    @DeleteMapping("/{noteId}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long noteId
    ) {
        noteService.delete(user.getUsername(), noteId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{noteId}/playback-target")
    public ApiResponse<NoteResponses.PlaybackTarget> playbackTarget(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long noteId
    ) {
        return ApiResponse.ok(noteService.playbackTarget(user.getUsername(), noteId));
    }
}
