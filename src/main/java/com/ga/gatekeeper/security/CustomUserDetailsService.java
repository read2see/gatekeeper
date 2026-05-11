package com.ga.gatekeeper.security;

import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRepository;
import com.ga.gatekeeper.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final UserPlatformRepository userPlatformRepository;

    public CustomUserDetailsService(UserRepository userRepository, UserPlatformRepository userPlatformRepository) {
        this.userRepository = userRepository;
        this.userPlatformRepository = userPlatformRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
        List<String> platformRoleCodes = userPlatformRepository.findByUserId(user.getId()).stream()
                .map(assignment -> assignment.getRole().getCode())
                .toList();

        return new GatekeeperUserDetails(user, platformRoleCodes);
    }

}
