package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.AuthMapper;
import com.ga.gatekeeper.dto.request.auth.LoginRequest;
import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import com.ga.gatekeeper.dto.response.auth.LoginResponse;
import com.ga.gatekeeper.dto.response.auth.RegisterResponse;
import com.ga.gatekeeper.exception.DuplicateEmailException;
import com.ga.gatekeeper.exception.EmailNotVerifiedException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.GatekeeperUserDetails;
import com.ga.gatekeeper.security.JwtUtils;
import jakarta.transaction.Transactional;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthMapper authMapper,
            AuthenticationManager authenticationManager,
            JwtUtils jwtUtils
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authMapper = authMapper;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
    }

    @Transactional
    public LoginResult login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        GatekeeperUserDetails userDetails = (GatekeeperUserDetails) authentication.getPrincipal();
        User user = userDetails.getUser();

        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        List<String> platformRoleCodes = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .toList();

        String token = jwtUtils.generateToken(user.getId(), user.getEmail(), platformRoleCodes);
        ResponseCookie cookie = jwtUtils.buildAuthCookie(token);
        LoginResponse response = authMapper.toLoginResponse(user);
        return new LoginResult(response, cookie);
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateEmailException("Email already exists.");
        }

        User user = authMapper.toUser(request, passwordEncoder.encode(request.password()));
        User saved = userRepository.save(user);
        return authMapper.toRegisterResponse(saved);
    }

    public ResponseCookie logout() {
        return jwtUtils.clearAuthCookie();
    }

    public record LoginResult(LoginResponse response, ResponseCookie cookie) {
    }
}
