package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.AuthMapper;
import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import com.ga.gatekeeper.dto.response.auth.RegisterResponse;
import com.ga.gatekeeper.exception.DuplicateEmailException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuthMapper authMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authMapper = authMapper;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request){
        if(userRepository.existsByEmail(request.email())){
            throw new DuplicateEmailException("Email already exists.");
        }

        User user = authMapper.toUser(request, passwordEncoder.encode(request.password()));
        User saved = userRepository.save(user);
        return authMapper.toRegisterResponse(saved);
    }
}
