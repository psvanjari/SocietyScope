package com.societyscope.bookmark.service;

import com.societyscope.bookmark.dto.SavedPropertyDto;
import com.societyscope.bookmark.dto.SavedSocietyDto;
import com.societyscope.bookmark.entity.SavedProperty;
import com.societyscope.bookmark.entity.SavedSociety;
import com.societyscope.bookmark.repository.SavedPropertyRepository;
import com.societyscope.bookmark.repository.SavedSocietyRepository;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.entity.Property;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.entity.Society;
import com.societyscope.society.service.SocietyService;
import com.societyscope.user.entity.User;
import com.societyscope.user.service.UserLookupService;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookmarkService {

    private static final int MAX_PAGE_SIZE = 50;

    private final SavedSocietyRepository savedSocietyRepository;
    private final SavedPropertyRepository savedPropertyRepository;
    private final UserLookupService userLookupService;
    private final SocietyService societyService;
    private final PropertyService propertyService;

    public BookmarkService(
            SavedSocietyRepository savedSocietyRepository,
            SavedPropertyRepository savedPropertyRepository,
            UserLookupService userLookupService,
            SocietyService societyService,
            PropertyService propertyService
    ) {
        this.savedSocietyRepository = savedSocietyRepository;
        this.savedPropertyRepository = savedPropertyRepository;
        this.userLookupService = userLookupService;
        this.societyService = societyService;
        this.propertyService = propertyService;
    }

    @Transactional
    public SavedSocietyDto saveSociety(
            Long societyId,
            AuthenticatedUser currentUser,
            String note
    ) {
        Long userId = requireUserId(currentUser);
        Society society = societyService.requireSocietyById(societyId);

        if (savedSocietyRepository.existsByUserIdAndSocietyId(userId, societyId)) {
            throw new ConflictException("Society is already saved.");
        }

        User user = userLookupService.requireActiveUserById(userId);
        SavedSociety saved = savedSocietyRepository.saveAndFlush(
                new SavedSociety(user, society, note)
        );

        return toSavedSocietyDto(saved);
    }

    public PageResponse<SavedSocietyDto> listSavedSocieties(
            AuthenticatedUser currentUser,
            int page,
            int size
    ) {
        Long userId = requireUserId(currentUser);
        Pageable pageable = buildPageable(page, size);

        return PageResponse.from(
                savedSocietyRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                        .map(this::toSavedSocietyDto)
        );
    }

    @Transactional
    public void removeSavedSociety(Long societyId, AuthenticatedUser currentUser) {
        Long userId = requireUserId(currentUser);

        SavedSociety bookmark = savedSocietyRepository.findByUserIdAndSocietyId(userId, societyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Saved society bookmark not found for society id: " + societyId
                ));

        savedSocietyRepository.delete(bookmark);
    }

    @Transactional
    public SavedPropertyDto saveProperty(
            Long propertyId,
            AuthenticatedUser currentUser,
            String note
    ) {
        Long userId = requireUserId(currentUser);

        // Enforce visibility rules so hidden drafts/samples return 404.
        propertyService.getPropertyById(propertyId, currentUser);

        if (savedPropertyRepository.existsByUserIdAndPropertyId(userId, propertyId)) {
            throw new ConflictException("Property is already saved.");
        }

        User user = userLookupService.requireActiveUserById(userId);
        Property property = propertyService.requirePropertyForModeration(propertyId);

        SavedProperty saved = savedPropertyRepository.saveAndFlush(
                new SavedProperty(user, property, note)
        );

        return toSavedPropertyDto(saved);
    }

    public PageResponse<SavedPropertyDto> listSavedProperties(
            AuthenticatedUser currentUser,
            int page,
            int size
    ) {
        Long userId = requireUserId(currentUser);
        Pageable pageable = buildPageable(page, size);

        return PageResponse.from(
                savedPropertyRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                        .map(this::toSavedPropertyDto)
        );
    }

    @Transactional
    public void removeSavedProperty(Long propertyId, AuthenticatedUser currentUser) {
        Long userId = requireUserId(currentUser);

        SavedProperty bookmark = savedPropertyRepository.findByUserIdAndPropertyId(userId, propertyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Saved property bookmark not found for property id: " + propertyId
                ));

        savedPropertyRepository.delete(bookmark);
    }

    private Long requireUserId(AuthenticatedUser currentUser) {
        if (currentUser == null || currentUser.userId() == null) {
            throw new AccessDeniedException("Authentication is required.");
        }
        return currentUser.userId();
    }

    private Pageable buildPageable(int page, int size) {
        if (page < 0) {
            throw new BusinessValidationException("Page number cannot be negative.");
        }
        int pageSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return PageRequest.of(page, pageSize);
    }

    private SavedSocietyDto toSavedSocietyDto(SavedSociety saved) {
        Society society = saved.getSociety();
        return new SavedSocietyDto(
                saved.getId(),
                society.getId(),
                society.getSocietyName(),
                society.getLocality().getLocalityCode(),
                society.getLocality().getLocalityName(),
                society.getVerificationStatus(),
                saved.getNote(),
                saved.getCreatedAt()
        );
    }

    private SavedPropertyDto toSavedPropertyDto(SavedProperty saved) {
        Property property = saved.getProperty();
        Society society = property.getSociety();
        return new SavedPropertyDto(
                saved.getId(),
                property.getId(),
                property.getPropertyTitle(),
                property.getListingStatus(),
                property.getMonthlyRentInr(),
                property.getLocality().getLocalityCode(),
                property.getLocality().getLocalityName(),
                society != null ? society.getId() : null,
                society != null ? society.getSocietyName() : null,
                saved.getNote(),
                saved.getCreatedAt()
        );
    }
}
