package com.ga.gatekeeper.security;

import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;

    public CustomUserDetailsService(UserRepository userRepository, UserPlatformRoleRepository userPlatformRoleRepository) {
        this.userRepository = userRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
        List<String> platformRoleCodes = userPlatformRoleRepository.findByUserId(user.getId()).stream()
                .map(assignment -> assignment.getRole().getCode())
                .toList();

        return new GatekeeperUserDetails(user, platformRoleCodes);
    }

}
