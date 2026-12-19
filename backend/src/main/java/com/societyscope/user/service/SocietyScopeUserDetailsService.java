package com.societyscope.user.service;

import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.user.entity.User;
import com.societyscope.user.repository.UserRepository;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class SocietyScopeUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public SocietyScopeUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String rawEmail) {

        if (rawEmail == null || rawEmail.isBlank()) {
            throw new UsernameNotFoundException("User not found");
        }


        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailNormalized(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found"
                ));

        return AuthenticatedUser.from(user);
    }
}