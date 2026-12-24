package com.societyscope.user.service;

import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserLookupServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserLookupService userLookupService;

    private User activeUser;

    @BeforeEach
    void setUp() {
        activeUser = new User(
                "Test User",
                "test@example.com",
                "hashed-password",
                UserRole.USER
        );
    }

    @Test
    void shouldReturnUserWhenAccountIsActive() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(activeUser));

        User result = userLookupService.requireActiveUserById(1L);

        assertNotNull(result);
        assertSame(activeUser, result);
        assertEquals(AccountStatus.ACTIVE, result.getAccountStatus());

        verify(userRepository).findById(1L);
    }

    @Test
    void shouldThrowResourceNotFoundWhenUserDoesNotExist() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> userLookupService.requireActiveUserById(99L)
        );

        verify(userRepository).findById(99L);
    }

    @Test
    void shouldRejectDeactivatedUser() {

        activeUser.deactivate();

        assertInactiveUserRejected();
    }

    @Test
    void shouldRejectSuspendedUser() {

        activeUser.suspend();

        assertInactiveUserRejected();
    }

    private void assertInactiveUserRejected() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(activeUser));

        assertThrows(
                BusinessValidationException.class,
                () -> userLookupService.requireActiveUserById(1L)
        );

        verify(userRepository).findById(1L);
    }

    @Test
    void shouldRejectAnonymizedUser() {

        activeUser.anonymize("anonymous-123@example.com");

        assertInactiveUserRejected();
    }
}