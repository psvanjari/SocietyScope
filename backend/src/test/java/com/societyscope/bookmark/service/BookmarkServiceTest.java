package com.societyscope.bookmark.service;

import com.societyscope.bookmark.dto.SavedPropertyDto;
import com.societyscope.bookmark.dto.SavedSocietyDto;
import com.societyscope.bookmark.entity.SavedProperty;
import com.societyscope.bookmark.entity.SavedSociety;
import com.societyscope.bookmark.repository.SavedPropertyRepository;
import com.societyscope.bookmark.repository.SavedSocietyRepository;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.Property;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.entity.Society;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.service.SocietyService;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.UserLookupService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookmarkServiceTest {

    @Mock
    private SavedSocietyRepository savedSocietyRepository;

    @Mock
    private SavedPropertyRepository savedPropertyRepository;

    @Mock
    private UserLookupService userLookupService;

    @Mock
    private SocietyService societyService;

    @Mock
    private PropertyService propertyService;

    @InjectMocks
    private BookmarkService bookmarkService;

    @Test
    void saveSociety_validRequest_persistsBookmark() {
        AuthenticatedUser viewer = createViewer(42L);
        User user = createUser(42L);
        Locality locality = mock(Locality.class);
        when(locality.getLocalityCode()).thenReturn("BANER");
        when(locality.getLocalityName()).thenReturn("Baner");

        Society society = mock(Society.class);
        when(society.getId()).thenReturn(10L);
        when(society.getSocietyName()).thenReturn("Green Valley");
        when(society.getLocality()).thenReturn(locality);
        when(society.getVerificationStatus()).thenReturn(VerificationStatus.VERIFIED);

        when(societyService.requireSocietyById(10L)).thenReturn(society);
        when(savedSocietyRepository.existsByUserIdAndSocietyId(42L, 10L)).thenReturn(false);
        when(userLookupService.requireActiveUserById(42L)).thenReturn(user);
        when(savedSocietyRepository.saveAndFlush(any(SavedSociety.class)))
                .thenAnswer(invocation -> {
                    SavedSociety saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 101L);
                    return saved;
                });

        SavedSocietyDto result = bookmarkService.saveSociety(10L, viewer, "  Great clubhouse ");

        assertEquals(101L, result.id());
        assertEquals(10L, result.societyId());
        assertEquals("Green Valley", result.societyName());
        assertEquals("Great clubhouse", result.note());
    }

    @Test
    void saveSociety_duplicate_throwsConflict() {
        AuthenticatedUser viewer = createViewer(42L);
        Society society = mock(Society.class);

        when(societyService.requireSocietyById(10L)).thenReturn(society);
        when(savedSocietyRepository.existsByUserIdAndSocietyId(42L, 10L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> bookmarkService.saveSociety(10L, viewer, null));
        verify(savedSocietyRepository, never()).saveAndFlush(any());
    }

    @Test
    void saveProperty_hiddenDraft_propagatesNotFoundWithoutSaving() {
        AuthenticatedUser viewer = createViewer(42L);
        when(propertyService.getPropertyById(55L, viewer))
                .thenThrow(new ResourceNotFoundException("Property not found with id: 55"));

        assertThrows(ResourceNotFoundException.class, () -> bookmarkService.saveProperty(55L, viewer, "Note"));
        verifyNoInteractions(savedPropertyRepository);
    }

    @Test
    void saveProperty_visibleProperty_persistsBookmark() {
        AuthenticatedUser viewer = createViewer(42L);
        User user = createUser(42L);
        Locality locality = mock(Locality.class);
        when(locality.getLocalityCode()).thenReturn("BANER");
        when(locality.getLocalityName()).thenReturn("Baner");

        Property property = mock(Property.class);
        when(property.getId()).thenReturn(55L);
        when(property.getPropertyTitle()).thenReturn("2 BHK Baner");
        when(property.getListingStatus()).thenReturn(ListingStatus.APPROVED);
        when(property.getMonthlyRentInr()).thenReturn(BigDecimal.valueOf(28000));
        when(property.getLocality()).thenReturn(locality);

        when(savedPropertyRepository.existsByUserIdAndPropertyId(42L, 55L)).thenReturn(false);
        when(userLookupService.requireActiveUserById(42L)).thenReturn(user);
        when(propertyService.requirePropertyForModeration(55L)).thenReturn(property);
        when(savedPropertyRepository.saveAndFlush(any(SavedProperty.class)))
                .thenAnswer(invocation -> {
                    SavedProperty saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 202L);
                    return saved;
                });

        SavedPropertyDto dto = bookmarkService.saveProperty(55L, viewer, "Shortlist");

        assertEquals(202L, dto.id());
        assertEquals(55L, dto.propertyId());
        assertEquals("Shortlist", dto.note());
    }

    @Test
    void removeSavedProperty_missing_throwsNotFound() {
        AuthenticatedUser viewer = createViewer(42L);
        when(savedPropertyRepository.findByUserIdAndPropertyId(42L, 999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookmarkService.removeSavedProperty(999L, viewer));
        verify(savedPropertyRepository, never()).delete(any());
    }

    private AuthenticatedUser createViewer(Long id) {
        return new AuthenticatedUser(id, "user" + id + "@societyscope.dev", "hash", UserRole.USER, AccountStatus.ACTIVE);
    }

    private User createUser(Long id) {
        User user = new User("User " + id, "user" + id + "@societyscope.dev", "hash", UserRole.USER);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
