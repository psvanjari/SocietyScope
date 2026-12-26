package com.societyscope.bookmark.controller;

import com.societyscope.bookmark.dto.SaveBookmarkRequest;
import com.societyscope.bookmark.dto.SavedPropertyDto;
import com.societyscope.bookmark.dto.SavedSocietyDto;
import com.societyscope.bookmark.service.BookmarkService;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.web.PageResponse;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bookmarks")
public class BookmarkController {

    private final BookmarkService bookmarkService;

    public BookmarkController(BookmarkService bookmarkService) {
        this.bookmarkService = bookmarkService;
    }

    @GetMapping("/societies")
    public ResponseEntity<PageResponse<SavedSocietyDto>> listSavedSocieties(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                bookmarkService.listSavedSocieties(currentUser, page, size)
        );
    }

    @PostMapping("/societies/{societyId}")
    public ResponseEntity<SavedSocietyDto> saveSociety(
            @PathVariable Long societyId,
            @Valid @RequestBody(required = false) SaveBookmarkRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        String note = request == null ? null : request.note();
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(bookmarkService.saveSociety(societyId, currentUser, note));
    }

    @DeleteMapping("/societies/{societyId}")
    public ResponseEntity<Void> removeSavedSociety(
            @PathVariable Long societyId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        bookmarkService.removeSavedSociety(societyId, currentUser);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/properties")
    public ResponseEntity<PageResponse<SavedPropertyDto>> listSavedProperties(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                bookmarkService.listSavedProperties(currentUser, page, size)
        );
    }

    @PostMapping("/properties/{propertyId}")
    public ResponseEntity<SavedPropertyDto> saveProperty(
            @PathVariable Long propertyId,
            @Valid @RequestBody(required = false) SaveBookmarkRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        String note = request == null ? null : request.note();
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(bookmarkService.saveProperty(propertyId, currentUser, note));
    }

    @DeleteMapping("/properties/{propertyId}")
    public ResponseEntity<Void> removeSavedProperty(
            @PathVariable Long propertyId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        bookmarkService.removeSavedProperty(propertyId, currentUser);
        return ResponseEntity.noContent().build();
    }
}
