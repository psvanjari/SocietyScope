package com.societyscope.bookmark.controller;

import com.societyscope.bookmark.dto.SavedPropertyDto;
import com.societyscope.bookmark.dto.SavedSocietyDto;
import com.societyscope.bookmark.service.BookmarkService;
import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.SocietyScopeUserDetailsService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookmarkController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class BookmarkControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookmarkService bookmarkService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService societyScopeUserDetailsService;

    private AuthenticatedUser testUser() {
        return new AuthenticatedUser(42L, "user42@societyscope.dev", "hash", UserRole.USER, AccountStatus.ACTIVE);
    }

    @Test
    void listSavedProperties_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/bookmarks/properties"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(bookmarkService);
    }

    @Test
    void saveSociety_emptyBody_returns201() throws Exception {
        AuthenticatedUser viewer = testUser();
        SavedSocietyDto dto = new SavedSocietyDto(
                1L, 10L, "Green Valley", "BANER", "Baner",
                VerificationStatus.VERIFIED, null, Instant.now()
        );
        when(bookmarkService.saveSociety(10L, viewer, null)).thenReturn(dto);

        mockMvc.perform(post("/api/v1/bookmarks/societies/10")
                        .with(user(viewer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.societyId").value(10))
                .andExpect(jsonPath("$.societyName").value("Green Valley"));
    }

    @Test
    void saveProperty_noteExceeding500Chars_returns400() throws Exception {
        String longNote = "a".repeat(501);

        mockMvc.perform(post("/api/v1/bookmarks/properties/55")
                        .with(user(testUser()))
                        .contentType(APPLICATION_JSON)
                        .content("{\"note\":\"" + longNote + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("note"));

        verifyNoInteractions(bookmarkService);
    }

    @Test
    void listSavedProperties_authenticated_returns200() throws Exception {
        AuthenticatedUser viewer = testUser();
        when(bookmarkService.listSavedProperties(viewer, 0, 20))
                .thenReturn(new PageResponse<SavedPropertyDto>(List.of(), 0, 20, 0, 0, true, true));

        mockMvc.perform(get("/api/v1/bookmarks/properties")
                        .with(user(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    void removeSavedProperty_authenticated_returns204() throws Exception {
        AuthenticatedUser viewer = testUser();

        mockMvc.perform(delete("/api/v1/bookmarks/properties/55")
                        .with(user(viewer)))
                .andExpect(status().isNoContent());

        verify(bookmarkService).removeSavedProperty(55L, viewer);
    }
}
